package com.rag.edu.knowledge.service.rag;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rag.edu.common.BizException;
import com.rag.edu.common.ErrorText;
import com.rag.edu.config.RagProperties;
import com.rag.edu.knowledge.dto.KbDtos.KbConfig;
import com.rag.edu.course.entity.Course;
import com.rag.edu.knowledge.entity.DocChunk;
import com.rag.edu.knowledge.entity.DocResource;
import com.rag.edu.course.mapper.CourseMapper;
import com.rag.edu.knowledge.mapper.DocChunkMapper;
import com.rag.edu.knowledge.mapper.DocResourceMapper;
import com.rag.edu.knowledge.service.KbConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * RAG 摄入链路:解析 -> 分块 -> 向量嵌入 -> 入库(Chroma)+ 落库(doc_chunk)。
 * 资料归属 resource 表,分块归属 resource_id。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IngestService {

    /**
     * 非预期异常写入 fail_reason 的"可操作"文案:fail_reason 会经前端 el-tooltip 展示给用户,
     * 故只给下一步动作提示,原始异常一律只进日志(见 ErrorText)。
     */
    private static final String PARSE_FAIL_REASON = "文档解析失败,请确认文件不是加密/扫描件后重试";

    private final DocResourceMapper resourceMapper;
    private final CourseMapper courseMapper;
    private final DocChunkMapper chunkMapper;
    private final TextExtractor extractor;
    private final TextChunker chunker;
    private final VectorStore vectorStore;
    private final KbConfigService kbConfigService;
    private final RagProperties props;
    private final TransactionTemplate transactions;

    /**
     * 解析指定资料并写入向量库,返回分块数量。失败时置 parse_status=2 并抛出异常。
     */
    // ponytail:单Java实例用全局锁串行摄取/删除;并行量增大或多实例时升级为资源级数据库租约。
    public synchronized int ingest(Long resourceId) {
        DocResource res = resourceMapper.selectById(resourceId);
        if (res == null) {
            throw new BizException("资料不存在");
        }
        Course course = courseMapper.selectById(res.getCourseId());
        if (course == null) {
            throw new BizException("所属课程不存在");
        }
        KbConfig cfg = kbConfigService.get();
        Path path = Path.of(props.getUploadDir(), res.getFileUrl());
        String generation = UUID.randomUUID().toString();
        try {
            List<TextExtractor.Segment> segments = extractor.extract(path.toFile(), res.getFileType());
            List<TextChunker.Chunk> chunks = chunker.chunk(segments, cfg.chunkSize(), cfg.chunkOverlap());
            if (chunks.isEmpty()) {
                throw new BizException("未解析到文本内容");
            }
            // 新代次先写Chroma,在MySQL切换前不可检索;任何嵌入失败都不破坏旧索引。
            List<Document> aiDocs = new ArrayList<>();
            for (int i = 0; i < chunks.size(); i++) {
                TextChunker.Chunk chunk = chunks.get(i);
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("docId", String.valueOf(resourceId));
                metadata.put("docTitle", res.getTitle());
                metadata.put("courseId", String.valueOf(res.getCourseId()));
                metadata.put("courseName", course.getCourseName());
                metadata.put("page", chunk.page() == null ? "" : String.valueOf(chunk.page()));
                metadata.put("generation", generation);
                metadata.put("vectorId", vectorId(resourceId, generation, i));
                aiDocs.add(new Document(vectorId(resourceId, generation, i), chunk.text(), metadata));
            }
            // 分批嵌入并写入向量库
            int batch = Math.max(props.getEmbedBatchSize(), 1);
            for (int from = 0; from < aiDocs.size(); from += batch) {
                vectorStore.add(aiDocs.subList(from, Math.min(from + batch, aiDocs.size())));
            }
            List<DocChunk> oldChunks = chunkMapper.selectList(
                    new LambdaQueryWrapper<DocChunk>().eq(DocChunk::getResourceId, resourceId));
            // 只有短MySQL事务切换分块和可见代次,不假定Chroma支持跨库事务。
            transactions.executeWithoutResult(status -> {
                chunkMapper.delete(new LambdaQueryWrapper<DocChunk>().eq(DocChunk::getResourceId, resourceId));
                for (int i = 0; i < chunks.size(); i++) {
                    DocChunk row = new DocChunk();
                    row.setResourceId(resourceId);
                    row.setChunkIndex(i);
                    row.setContent(chunks.get(i).text());
                    row.setPageNum(chunks.get(i).page());
                    row.setVectorId(vectorId(resourceId, generation, i));
                    chunkMapper.insert(row);
                }
                if (resourceMapper.activateGeneration(resourceId, chunks.size(), generation) == 0) {
                    throw new BizException("资料已删除,请刷新后重试");
                }
            });
            try {
                // 清理包含失败摄取留下的孤儿向量;旧无代次数据同时按原ID清理。
                vectorStore.delete("docId == '" + resourceId + "' && generation != '" + generation + "'");
                if (!oldChunks.isEmpty()) {
                    vectorStore.delete(oldChunks.stream().map(DocChunk::getVectorId).filter(java.util.Objects::nonNull).toList());
                }
            } catch (Exception e) {
                log.warn("旧索引清理失败,已隔离且可在重解析/删除时重试 resourceId={}: {}", resourceId, e.getMessage());
            }
            log.info("资料[{}]入库完成,共 {} 个分块", res.getTitle(), chunks.size());
            return chunks.size();
        } catch (BizException e) {
            cleanupGeneration(resourceId, generation);
            markFailed(res, e.getMessage());
            throw e;
        } catch (Exception e) {
            cleanupGeneration(resourceId, generation);
            // fail_reason 面向用户:给可操作文案而非原始异常;原始异常由 ErrorText 记入日志
            markFailed(res, PARSE_FAIL_REASON);
            throw new BizException(ErrorText.of("资料入库失败", e,
                    "resourceId=" + resourceId, "title=" + res.getTitle()));
        }
    }

    /** 删除某资料在向量库中的全部向量 */
    public void removeVectors(Long resourceId) {
        try {
            // 按元数据删除才能找到未成功写入doc_chunk的孤儿向量。
            vectorStore.delete("docId == '" + resourceId + "'");
        } catch (Exception e) {
            throw new BizException(ErrorText.of("向量删除失败", e, "resourceId=" + resourceId));
        }
    }

    private void cleanupGeneration(Long resourceId, String generation) {
        try {
            vectorStore.delete("docId == '" + resourceId + "' && generation == '" + generation + "'");
        } catch (Exception e) {
            log.warn("失败摄取清理未完成,代次不可见且删除时可重试 resourceId={} generation={}: {}",
                    resourceId, generation, e.getMessage());
        }
    }

    private void markFailed(DocResource res, String reason) {
        // 已有可用索引时保留成功状态及原代次,只记录此次重建失败。
        resourceMapper.markIngestFailed(res.getResourceId(), java.util.Objects.equals(res.getParseStatus(), 1) ? 1 : 2,
                reason == null ? null : reason.substring(0, Math.min(reason.length(), 490)));
    }

    private String vectorId(Long resourceId, String generation, int index) {
        return resourceId + "-" + generation + "-" + index;
    }
}
