package com.rag.edu.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.edu.community.controller.CommunityController;
import com.rag.edu.community.service.CommunityService;
import com.rag.edu.exam.controller.ExamController;
import com.rag.edu.exam.dto.QuestionDtos;
import com.rag.edu.exam.service.ExamPracticeService;
import com.rag.edu.learning.controller.StudyPlanController;
import com.rag.edu.learning.service.StudyPlanService;
import com.rag.edu.project.controller.ProjectController;
import com.rag.edu.project.dto.ProjectDtos;
import com.rag.edu.project.service.ProjectService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 输入契约回归防线(第 2 批:计划/出题/社区/项目)。
 * standalone MockMvc 走真实参数绑定与校验层;错误断言按项目约定 HTTP 200 + Result.code=400。
 * 达标证据另由真 HTTP 验证脚本(verify_input_contract.py)对运行中服务全量覆盖。
 */
class InputContractValidationTest {

    private static final ObjectMapper OM = new ObjectMapper();

    private final StudyPlanService planService = mock(StudyPlanService.class);
    private final ExamPracticeService examService = mock(ExamPracticeService.class);
    private final CommunityService communityService = mock(CommunityService.class);
    private final ProjectService projectService = mock(ProjectService.class);

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new StudyPlanController(planService),
                        new ExamController(examService),
                        new CommunityController(communityService),
                        new ProjectController(projectService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        LoginUser user = new LoginUser();
        user.setUserId(1L);
        UserContext.set(user);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private String body(Map<String, Object> payload) throws Exception {
        return OM.writeValueAsString(payload);
    }

    @Test
    void planBlankTitleRejected() throws Exception {
        mvc.perform(post("/api/plans").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("title", " "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void planTitleOverColumnWidthRejected() throws Exception {
        mvc.perform(post("/api/plans").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("title", "计".repeat(101)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void taskBlankTitleRejected() throws Exception {
        mvc.perform(post("/api/plans/1/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("title", ""))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void planValidRequestStillPasses() throws Exception {
        mvc.perform(post("/api/plans").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("title", "考研数学一轮"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        verify(planService).save(any(), any());
    }

    @Test
    void examGenerateMissingCourseRejected() throws Exception {
        mvc.perform(post("/api/exam/generate").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("count", 5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void examGenerateValidRequestStillPasses() throws Exception {
        mvc.perform(post("/api/exam/generate").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("courseId", 1, "count", 5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        verify(examService).generate(any(), any(QuestionDtos.GenerateReq.class));
    }

    @Test
    void examSubmitMissingAnswersRejected() throws Exception {
        mvc.perform(post("/api/exam/submit").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("examId", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void communityPostBlankTitleRejected() throws Exception {
        mvc.perform(post("/api/community/posts").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("title", "", "content", "正文"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void communityReplyBlankContentRejected() throws Exception {
        mvc.perform(post("/api/community/posts/1/answers").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("content", " "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void projectBlankTitleRejected() throws Exception {
        mvc.perform(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("projectTitle", "", "requirement", "需求"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void projectValidRequestStillPasses() throws Exception {
        mvc.perform(post("/api/projects").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("projectTitle", "图书管理系统", "requirement", "Java 实现"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        verify(projectService).create(any(), any(ProjectDtos.CreateReq.class));
    }
}
