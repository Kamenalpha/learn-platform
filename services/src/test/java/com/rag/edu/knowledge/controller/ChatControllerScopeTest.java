package com.rag.edu.knowledge.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.edu.common.BizException;
import com.rag.edu.common.LoginUser;
import com.rag.edu.common.UserContext;
import com.rag.edu.course.service.CourseAccessService;
import com.rag.edu.knowledge.dto.AssistantDtos.AssistantVO;
import com.rag.edu.knowledge.dto.ChatDtos.AskReq;
import com.rag.edu.knowledge.mapper.QaRecordMapper;
import com.rag.edu.knowledge.service.AssistantService;
import com.rag.edu.knowledge.service.rag.ChatService;
import jakarta.validation.Validation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChatControllerScopeTest {
    private final ChatService chat = mock(ChatService.class);
    private final AssistantService assistants = mock(AssistantService.class);
    private final CourseAccessService access = mock(CourseAccessService.class);
    private final ChatController controller = new ChatController(chat, mock(QaRecordMapper.class), assistants, access);

    @BeforeEach
    void login() {
        UserContext.set(new LoginUser(1L, "learner", 0));
    }

    @AfterEach
    void logout() {
        UserContext.clear();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void omittedCourseKeepsExistingManagedCourseScope(boolean streaming) {
        when(access.listManagedCourseIds(1L)).thenReturn(List.of(10L, 20L));

        invoke(streaming, new AskReq("session", "问题", null, null));

        verifyDispatch(streaming, List.of(10L, 20L), null);
        verifyNoInteractions(assistants);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void explicitCourseIsAuthorizedAndRestrictsRetrievalToOneCourse(boolean streaming) {
        invoke(streaming, new AskReq("session", "问题", null, 10L));

        verify(access).requireManagedCourse(10L, 1L);
        verify(access, never()).listManagedCourseIds(1L);
        verifyDispatch(streaming, List.of(10L), null);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void readableButUnmanagedCourseCannotReachChat(boolean streaming) {
        when(access.requireManagedCourse(20L, 1L)).thenThrow(new BizException(403, "无权操作该课程"));

        BizException error = assertThrows(BizException.class,
                () -> invoke(streaming, new AskReq("session", "问题", null, 20L)));

        assertEquals(403, error.getCode());
        verifyNoInteractions(chat);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void assistantAndExplicitCourseUseIntersection(boolean streaming) {
        AssistantVO assistant = assistant(List.of(10L, 20L));
        when(assistants.getDetail(7L, 1L)).thenReturn(assistant);

        invoke(streaming, new AskReq("session", "问题", 7L, 10L));

        verify(access).requireManagedCourse(10L, 1L);
        verifyDispatch(streaming, List.of(10L), assistant);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void managedCourseOutsideAssistantBindingCannotExpandScope(boolean streaming) {
        when(assistants.getDetail(7L, 1L)).thenReturn(assistant(List.of(10L)));

        BizException error = assertThrows(BizException.class,
                () -> invoke(streaming, new AskReq("session", "问题", 7L, 20L)));

        assertEquals(403, error.getCode());
        verifyNoInteractions(chat);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void unauthorizedAssistantIsRejectedEvenWithOwnedCourse(boolean streaming) {
        when(assistants.getDetail(7L, 1L)).thenThrow(new BizException(404, "助手不存在"));

        BizException error = assertThrows(BizException.class,
                () -> invoke(streaming, new AskReq("session", "问题", 7L, 10L)));

        assertEquals(404, error.getCode());
        verifyNoInteractions(chat);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void assistantWithoutExplicitCourseRetainsItsBindingIncludingEmptyScope(boolean streaming) {
        for (List<Long> scope : List.of(List.of(10L, 20L), List.<Long>of())) {
            AssistantVO assistant = assistant(scope);
            when(assistants.getDetail(7L, 1L)).thenReturn(assistant);

            invoke(streaming, new AskReq("session", "问题", 7L, null));

            verifyDispatch(streaming, scope, assistant);
        }
        verifyNoInteractions(access);
    }

    @Test
    void legacyJsonRemainsValidAndCourseIdMustBePositive() throws Exception {
        AskReq legacy = new ObjectMapper().readValue(
                "{\"sessionId\":\"session\",\"question\":\"问题\",\"assistantId\":null}", AskReq.class);
        assertNull(legacy.courseId());
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertTrue(validator.validate(legacy).isEmpty());
            for (Long courseId : List.of(0L, -1L)) {
                var errors = validator.validate(new AskReq("session", "问题", null, courseId));
                assertEquals(1, errors.size());
                assertEquals("courseId", errors.iterator().next().getPropertyPath().toString());
            }
        }
    }

    private void invoke(boolean streaming, AskReq request) {
        if (streaming) controller.askStream(request);
        else controller.ask(request);
    }

    private void verifyDispatch(boolean streaming, List<Long> scope, AssistantVO assistant) {
        if (streaming) verify(chat).askStream(1L, "session", "问题", scope, assistant);
        else verify(chat).ask(1L, "session", "问题", scope, assistant);
    }

    private static AssistantVO assistant(List<Long> courses) {
        return new AssistantVO(7L, "助手", "", "", "", 0.7, "default", 3, 1, 0, courses);
    }
}
