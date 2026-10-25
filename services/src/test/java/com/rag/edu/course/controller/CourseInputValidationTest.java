package com.rag.edu.course.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.edu.common.GlobalExceptionHandler;
import com.rag.edu.common.LoginUser;
import com.rag.edu.common.UserContext;
import com.rag.edu.course.service.ChapterService;
import com.rag.edu.course.service.CourseService;
import com.rag.edu.course.service.KnowledgePointService;
import com.rag.edu.course.service.SubjectService;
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
 * course 域输入契约回归防线:standalone MockMvc 走真实的参数绑定与校验层
 * (直 new Controller 调用方法不经过 @Valid 生效点,测不到本契约)。
 * 错误断言按项目约定:HTTP 200 + Result.code=400;合法请求不得被校验收紧。
 */
class CourseInputValidationTest {

    private static final ObjectMapper OM = new ObjectMapper();

    private final CourseService courseService = mock(CourseService.class);
    private final SubjectService subjectService = mock(SubjectService.class);
    private final ChapterService chapterService = mock(ChapterService.class);
    private final KnowledgePointService kpService = mock(KnowledgePointService.class);

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new CourseController(courseService),
                        new SubjectController(subjectService),
                        new ChapterController(chapterService),
                        new KnowledgePointController(kpService))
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

    private String body(Map<String, Object> payload) throws Exception {
        return OM.writeValueAsString(payload);
    }

    @Test
    void courseBlankNameRejected() throws Exception {
        mvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("subjectId", 1, "courseName", "  "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void courseNameOverColumnWidthRejected() throws Exception {
        mvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("subjectId", 1, "courseName", "课".repeat(101)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void courseMissingSubjectRejected() throws Exception {
        mvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("courseName", "高等数学"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void courseValidRequestStillPasses() throws Exception {
        mvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("subjectId", 1, "courseName", "高等数学(第一章)"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        verify(courseService).save(any(), any());
    }

    @Test
    void subjectBlankNameRejected() throws Exception {
        mvc.perform(post("/api/subjects").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("subjectName", ""))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void chapterMissingCourseRejected() throws Exception {
        mvc.perform(post("/api/chapters").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("chapterName", "第一章 函数"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void kpBlankNameRejected() throws Exception {
        Map<String, Object> payload = new HashMap<>();
        payload.put("chapterId", 1);
        payload.put("kpName", " ");
        mvc.perform(post("/api/knowledge-points").contentType(MediaType.APPLICATION_JSON)
                        .content(body(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void subjectValidRequestStillPasses() throws Exception {
        mvc.perform(post("/api/subjects").contentType(MediaType.APPLICATION_JSON)
                        .content(body(Map.of("subjectName", "数学"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        verify(subjectService).save(any());
    }
}
