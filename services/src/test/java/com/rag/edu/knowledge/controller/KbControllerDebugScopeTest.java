package com.rag.edu.knowledge.controller;

import com.rag.edu.common.BizException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 检索调试接口的课程范围:可以缩小到部分管理课程,不能借此检索未管理的课程。 */
class KbControllerDebugScopeTest {

    @Test
    void defaultsToAllManagedCourses() {
        assertEquals(List.of(1L, 2L, 3L), KbController.resolveDebugScope(List.of(1L, 2L, 3L), null));
        assertEquals(List.of(1L, 2L, 3L), KbController.resolveDebugScope(List.of(1L, 2L, 3L), List.of()));
    }

    @Test
    void narrowsToRequestedManagedCoursesWithoutDuplicates() {
        assertEquals(List.of(3L, 1L), KbController.resolveDebugScope(List.of(1L, 2L, 3L), List.of(3L, 1L, 3L)));
    }

    @Test
    void rejectsCoursesOutsideManagedScope() {
        assertThrows(BizException.class, () -> KbController.resolveDebugScope(List.of(1L, 2L), List.of(2L, 9L)));
        assertThrows(BizException.class, () -> KbController.resolveDebugScope(List.of(), List.of(1L)));
        assertThrows(BizException.class, () -> KbController.resolveDebugScope(null, List.of(1L)));
    }
}
