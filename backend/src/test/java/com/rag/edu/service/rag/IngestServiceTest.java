package com.rag.edu.service.rag;

import com.rag.edu.common.BizException;
import com.rag.edu.config.RagProperties;
import com.rag.edu.dto.KbDtos.KbConfig;
import com.rag.edu.entity.Course;
import com.rag.edu.entity.DocResource;
import com.rag.edu.mapper.CourseMapper;
import com.rag.edu.mapper.DocChunkMapper;
import com.rag.edu.mapper.DocResourceMapper;
import com.rag.edu.service.KbConfigService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.vectorstore.VectorStore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
            extractor, chunker, vectorStore, kbConfigService, props);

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

        // fail_reason 是给用户看的"下一步动作"提示,而非原始异常
        ArgumentCaptor<DocResource> captor = ArgumentCaptor.forClass(DocResource.class);
        verify(resourceMapper).updateById(captor.capture());
        DocResource saved = captor.getValue();
        assertEquals(2, saved.getParseStatus());
        assertEquals("文档解析失败,请确认文件不是加密/扫描件后重试", saved.getFailReason());
        assertFalse(saved.getFailReason().contains("poppler"));
        assertFalse(saved.getFailReason().contains("/opt/secret"));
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

        // fail_reason 存业务自撰的可操作提示(而非原始异常)
        ArgumentCaptor<DocResource> captor = ArgumentCaptor.forClass(DocResource.class);
        verify(resourceMapper).updateById(captor.capture());
        DocResource saved = captor.getValue();
        assertEquals(2, saved.getParseStatus());
        assertEquals("未解析到文本内容", saved.getFailReason());
    }
}
