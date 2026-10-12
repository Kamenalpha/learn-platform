package com.rag.edu.knowledge.service;

import com.rag.edu.course.service.CourseAccessService;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rag.edu.common.BizException;
import com.rag.edu.common.ErrorText;
import com.rag.edu.config.RagProperties;
import com.rag.edu.knowledge.entity.DocChunk;
import com.rag.edu.knowledge.entity.DocResource;
import com.rag.edu.knowledge.mapper.DocChunkMapper;
import com.rag.edu.knowledge.mapper.DocResourceMapper;
import com.rag.edu.knowledge.service.rag.IngestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 资料管理:上传 / 列表 / 详情 / 删除 / 重新解析 / 文件预览。
 * 可见性:私有(0)。上传人即资料归属者。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentService {

    private static final Set<String> ALLOWED_EXT = Set.of("pdf", "doc", "docx", "ppt", "pptx", "txt");

    private final DocResourceMapper resourceMapper;
    private final DocChunkMapper chunkMapper;
    private final IngestService ingestService;
    private final RagProperties props;
    private final CourseAccessService courseAccessService;
    private final TransactionTemplate transactions;

    /** 上传资料并自动触发解析入库,返回资料信息 */
    public DocResource upload(MultipartFile file, Long courseId, Long uploaderId) {
        courseAccessService.requireManagedCourse(courseId, uploaderId);
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要上传的文件");
        }
        String original = file.getOriginalFilename() == null ? "未命名" : file.getOriginalFilename();
        String ext = extOf(original);
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BizException("仅支持 pdf / word(doc,docx) / ppt(ppt,pptx) / txt 格式");
        }
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            Path dir = Path.of(props.getUploadDir());
            Files.createDirectories(dir);
            file.transferTo(dir.resolve(storedName).toAbsolutePath());
        } catch (IOException e) {
            throw new BizException(ErrorText.of("文件保存失败", e,
                    "uploaderId=" + uploaderId, "courseId=" + courseId));
        }

        DocResource res = new DocResource();
        res.setUserId(uploaderId);
        res.setCourseId(courseId);
        res.setTitle(stripExt(original));
        res.setFileType(fileTypeOf(ext));
        res.setFileUrl(storedName);
        res.setFileSize(file.getSize());
        res.setParseStatus(0);
        res.setVisibility(0);
        res.setAuditStatus(0);
        resourceMapper.insert(res);

        // 同步解析入库(课件一般几十页,耗时数秒;失败不影响记录,可重新解析)
        try {
            ingestService.ingest(res.getResourceId());
        } catch (Exception e) {
            log.warn("资料[{}]自动解析失败: {}", original, e.getMessage());
        }
        return resourceMapper.selectById(res.getResourceId());
    }

    public List<DocResource> list(Long courseId, Long userId) {
        if (courseId != null) {
            courseAccessService.requireReadableCourse(courseId, userId);
        }
        LambdaQueryWrapper<DocResource> wrapper = new LambdaQueryWrapper<>();
        if (courseId != null) {
            wrapper.eq(DocResource::getCourseId, courseId);
        }
        wrapper.and(w -> w.eq(DocResource::getUserId, userId)
                .or().eq(DocResource::getVisibility, 1)
                .eq(DocResource::getAuditStatus, 1));
        wrapper.orderByDesc(DocResource::getCreateTime);
        return resourceMapper.selectList(wrapper).stream()
                .filter(resource -> courseAccessService.canReadResource(resource.getResourceId(), userId))
                .toList();
    }

    public Map<String, Object> detail(Long resourceId, Long userId) {
        DocResource res = courseAccessService.requireReadableResource(resourceId, userId);
        List<DocChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<DocChunk>()
                .eq(DocChunk::getResourceId, resourceId).orderByAsc(DocChunk::getChunkIndex));
        return Map.of("resource", res, "chunks", chunks);
    }

    /** 删除资料:清理向量 + 分块 + 文件 + 记录(归属者或管理员) */
    public void delete(Long resourceId, Long userId) {
        synchronized (ingestService) {
            DocResource res = courseAccessService.requireManagedResource(resourceId, userId);
            ingestService.removeVectors(resourceId);
            try {
                Files.deleteIfExists(Path.of(props.getUploadDir(), res.getFileUrl()));
            } catch (IOException e) {
                throw new BizException(ErrorText.of("源文件删除失败", e, "resourceId=" + resourceId));
            }
            // 外部清理失败保留资源元数据供重试;业务库删除只用短事务。
            transactions.executeWithoutResult(status -> {
                chunkMapper.delete(new LambdaQueryWrapper<DocChunk>().eq(DocChunk::getResourceId, resourceId));
                resourceMapper.deleteById(resourceId);
            });
        }
    }

    /** 重新解析(调整分块参数后可重建向量;归属者或管理员) */
    public int reparse(Long resourceId, Long userId) {
        courseAccessService.requireManagedResource(resourceId, userId);
        return ingestService.ingest(resourceId);
    }

    /** 设置资料可见性(归属者或管理员):公开(1)会(重新)进入审核,通过后游客可见 */
    public void setVisibility(Long resourceId, Integer visibility, Long userId) {
        courseAccessService.requireManagedResource(resourceId, userId);
        if (visibility == null || visibility < 0 || visibility > 2) {
            throw new BizException("非法的可见性取值");
        }
        // 只写用户请求的字段,避免旧资源快照覆盖正在切换的向量代次。
        resourceMapper.setVisibility(resourceId, visibility);
    }

    /** 文件预览/下载 */
    public Map<String, Object> loadFile(Long resourceId, Long userId) {
        DocResource res = courseAccessService.requireReadableResource(resourceId, userId);
        Path path = Path.of(props.getUploadDir(), res.getFileUrl());
        if (!Files.exists(path)) {
            throw new BizException("源文件已丢失");
        }
        String contentType = switch (res.getFileType()) {
            case "pdf" -> MediaType.APPLICATION_PDF_VALUE;
            case "word" -> res.getFileUrl().endsWith(".docx")
                    ? "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    : "application/msword";
            case "ppt" -> res.getFileUrl().endsWith(".pptx")
                    ? "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                    : "application/vnd.ms-powerpoint";
            default -> MediaType.TEXT_PLAIN_VALUE;
        };
        return Map.of("resource", new FileSystemResource(path),
                "contentType", contentType,
                "filename", res.getTitle() + "." + extOf(res.getFileUrl()));
    }

    private static String extOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase();
    }

    private static String fileTypeOf(String ext) {
        return switch (ext) {
            case "pdf" -> "pdf";
            case "doc", "docx" -> "word";
            case "ppt", "pptx" -> "ppt";
            default -> "txt";
        };
    }

    private static String stripExt(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? name : name.substring(0, dot);
    }

}
