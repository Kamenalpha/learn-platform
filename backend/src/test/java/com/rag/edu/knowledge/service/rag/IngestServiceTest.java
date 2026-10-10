package com.rag.edu.knowledge.service.rag;

import com.rag.edu.common.BizException;
import com.rag.edu.config.RagProperties;
import com.rag.edu.knowledge.dto.KbDtos.KbConfig;
import com.rag.edu.course.entity.Course;
import com.rag.edu.knowledge.entity.DocResource;
import com.rag.edu.course.mapper.CourseMapper;
import com.rag.edu.knowledge.mapper.DocChunkMapper;
import com.rag.edu.knowledge.mapper.DocResourceMapper;
import com.rag.edu.knowledge.service.KbConfigService;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.vectorstore.VectorStore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import com.rag.edu.knowledge.entity.DocChunk;

/**
 * 入库失败时 fail_reason 的用户可见文案:给可操作提示,不泄漏原始异常(前端 el-tooltip 展示)。
 */
class IngestServiceTest {

    private final DocResourceMapper resourceMapper = mock(DocResourceMapper.class);
    private final CourseMapper courseMapper = mock(CourseMapper.class);
    private final DocChunkMapper chunkMapper = mock(DocChunkMapper.class);
    private final TextExtractor extractor = mock(TextExtractor.class);
    private final TextChunker chunker = mock(TextChunker.class);
    private final VectorStore vectorStore = mock(VectorStore.class);
    private final KbConfigService kbConfigService = mock(KbConfigService.class);
    private final RagProperties props = mock(RagProperties.class);

    private final IngestService service = new IngestService(resourceMapper, courseMapper, chunkMapper,
            extractor, chunker, vectorStore, kbConfigService, props,
            new TransactionTemplate(mock(PlatformTransactionManager.class)));

    @Test
    void parseFailureStoresActionableFailReasonWithoutRawException() {
        DocResource res = new DocResource();
        res.setResourceId(7L);
        res.setCourseId(2L);
        res.setTitle("讲义");
        res.setFileUrl("abc.pdf");
        res.setFileType("pdf");
        Course course = new Course();
        course.setCourseName("操作系统");
        when(resourceMapper.selectById(7L)).thenReturn(res);
        when(courseMapper.selectById(2L)).thenReturn(course);
        when(kbConfigService.get()).thenReturn(new KbConfig(10, 0.3, 800, 100, null, false));
        when(props.getUploadDir()).thenReturn("uploads");
        when(extractor.extract(any(), any()))
                .thenThrow(new RuntimeException("poppler: /opt/secret/abc.pdf is encrypted"));

        BizException error = assertThrows(BizException.class, () -> service.ingest(7L));

        // 对外异常文案不含内部细节
        assertEquals("资料入库失败,请稍后重试", error.getMessage());

        ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);
        verify(resourceMapper).markIngestFailed(eq(7L), eq(2), reason.capture());
        assertEquals("文档解析失败,请确认文件不是加密/扫描件后重试", reason.getValue());
        assertFalse(reason.getValue().contains("poppler"));
        assertFalse(reason.getValue().contains("/opt/secret"));
    }

    @Test
    void bizExceptionBranchRethrowsOriginalMessageAndStoresItAsFailReason() {
        DocResource res = new DocResource();
        res.setResourceId(7L);
        res.setCourseId(2L);
        res.setTitle("讲义");
        res.setFileUrl("abc.pdf");
        res.setFileType("pdf");
        Course course = new Course();
        course.setCourseName("操作系统");
        when(resourceMapper.selectById(7L)).thenReturn(res);
        when(courseMapper.selectById(2L)).thenReturn(course);
        when(kbConfigService.get()).thenReturn(new KbConfig(10, 0.3, 800, 100, null, false));
        when(props.getUploadDir()).thenReturn("uploads");
        when(extractor.extract(any(), any())).thenThrow(new BizException("未解析到文本内容"));

        BizException error = assertThrows(BizException.class, () -> service.ingest(7L));

        // BizException 分支原样重抛,不经 ErrorText 二次包装(这正是刻意保留 e.getMessage() 的理由)
        assertEquals("未解析到文本内容", error.getMessage());

        verify(resourceMapper).markIngestFailed(7L, 2, "未解析到文本内容");
    }
    @Test
    void partialEmbeddingFailureKeepsOldIndexAndCleansOnlyStagingGeneration() {
        DocResource res = configuredResource();
        res.setParseStatus(1);
        res.setVectorGeneration("old-generation");
        when(props.getEmbedBatchSize()).thenReturn(1);
        when(extractor.extract(any(), any())).thenReturn(List.of(new TextExtractor.Segment(1, "内容")));
        when(chunker.chunk(anyList(), anyInt(), anyInt())).thenReturn(List.of(
                new TextChunker.Chunk("第一块", 1), new TextChunker.Chunk("第二块", 2)));
        AtomicInteger batches = new AtomicInteger();
        doAnswer(inv -> { if (batches.incrementAndGet() == 2) throw new RuntimeException("embed down"); return null; })
                .when(vectorStore).add(anyList());
        assertThrows(BizException.class, () -> service.ingest(7L));
        verify(chunkMapper, never()).delete(any());
        verify(resourceMapper, never()).activateGeneration(any(), anyInt(), anyString());
        assertEquals(1, res.getParseStatus());
        assertEquals("old-generation", res.getVectorGeneration());
        ArgumentCaptor<String> deleted = ArgumentCaptor.forClass(String.class);
        verify(vectorStore).delete(deleted.capture());
        org.junit.jupiter.api.Assertions.assertTrue(deleted.getValue().contains("generation =="));
        assertFalse(deleted.getValue().contains("old-generation"));
    }

    @Test
    void successfulRebuildActivatesOnlyAfterAllNewVectorsArePrepared() {
        configuredResource();
        when(props.getEmbedBatchSize()).thenReturn(1);
        when(extractor.extract(any(), any())).thenReturn(List.of(new TextExtractor.Segment(1, "内容")));
        when(chunker.chunk(anyList(), anyInt(), anyInt())).thenReturn(List.of(new TextChunker.Chunk("内容", 1)));
        when(chunkMapper.selectList(any())).thenReturn(List.of());
        when(resourceMapper.activateGeneration(eq(7L), eq(1), anyString())).thenReturn(1);
        assertEquals(1, service.ingest(7L));
        var order = inOrder(vectorStore, chunkMapper, resourceMapper);
        order.verify(vectorStore).add(anyList());
        order.verify(chunkMapper).delete(any());
        order.verify(chunkMapper).insert(any(DocChunk.class));
        order.verify(resourceMapper).activateGeneration(eq(7L), eq(1), anyString());
        order.verify(vectorStore).delete(anyString());
    }

    @Test
    void deletingVectorsFailsExplicitlySoResourceMetadataCanBeRetainedForRetry() {
        doThrow(new RuntimeException("chroma down")).when(vectorStore).delete("docId == '7'");
        assertThrows(BizException.class, () -> service.removeVectors(7L));
        verify(chunkMapper, never()).selectList(any());
        verify(chunkMapper, never()).delete(any());
    }

    private DocResource configuredResource() {
        DocResource res = new DocResource();
        res.setResourceId(7L); res.setCourseId(2L); res.setTitle("讲义");
        res.setFileUrl("abc.pdf"); res.setFileType("pdf");
        Course course = new Course(); course.setCourseName("操作系统");
        when(resourceMapper.selectById(7L)).thenReturn(res);
        when(courseMapper.selectById(2L)).thenReturn(course);
        when(kbConfigService.get()).thenReturn(new KbConfig(10, 0.3, 800, 100, null, false));
        when(props.getUploadDir()).thenReturn("uploads");
        return res;
    }

}
