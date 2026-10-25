package com.rag.edu.knowledge.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.edu.common.GlobalExceptionHandler;
import com.rag.edu.common.LoginUser;
import com.rag.edu.common.UserContext;
import com.rag.edu.course.service.CourseAccessService;
import com.rag.edu.knowledge.mapper.DocResourceMapper;
import com.rag.edu.knowledge.service.DocumentService;
import com.rag.edu.knowledge.service.AssistantService;
import com.rag.edu.knowledge.service.KbConfigService;
import com.rag.edu.knowledge.service.rag.RetrievalService;
import com.rag.edu.config.RagProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 输入契约回归防线(第 3 批:knowledge 域剩余)。
 * KbConfig 存于 Redis 无 DDL 列宽依据,只补 @Valid 生效点不加字段约束,
 * 用例验证其任意合法 body 不被收紧。
 */
class KnowledgeInputValidationTest {

    private static final ObjectMapper OM = new ObjectMapper();

    private final AssistantService assistantService = mock(AssistantService.class);
    private final KbConfigService kbConfigService = mock(KbConfigService.class);
    private final DocumentService documentService = mock(DocumentService.class);
    private final DocResourceMapper resourceMapper = mock(DocResourceMapper.class);
    private final RagProperties props = mock(RagProperties.class);
    private final RetrievalService retrievalService = mock(RetrievalService.class);
    private final CourseAccessService courseAccessService = mock(CourseAccessService.class);

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new AssistantController(assistantService),
                        new KbController(kbConfigService, documentService, resourceMapper,
                                props, retrievalService, courseAccessService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        LoginUser admin = new LoginUser();
        admin.setUserId(1L);
        admin.setRole(1);
        UserContext.set(admin);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void assistantBlankNameRejected() throws Exception {
        mvc.perform(post("/api/assistants").contentType(MediaType.APPLICATION_JSON)
                        .content(OM.writeValueAsString(Map.of("name", " "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void assistantNameOverColumnWidthRejected() throws Exception {
        mvc.perform(post("/api/assistants").contentType(MediaType.APPLICATION_JSON)
                        .content(OM.writeValueAsString(Map.of("name", "助".repeat(101)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void assistantValidRequestStillPasses() throws Exception {
        mvc.perform(post("/api/assistants").contentType(MediaType.APPLICATION_JSON)
                        .content(OM.writeValueAsString(Map.of("name", "数学辅导助手"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        verify(assistantService).save(any(), any());
    }

    @Test
    void kbConfigPartialBodyNotTightened() throws Exception {
        mvc.perform(put("/api/admin/kb/config").contentType(MediaType.APPLICATION_JSON)
                        .content(OM.writeValueAsString(Map.of("topK", 5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }
}
