package com.rag.edu.learning.service;

import com.rag.edu.common.BizException;
import com.rag.edu.learning.dto.ReviewDtos.ReviewCard;
import com.rag.edu.learning.dto.ReviewDtos.ReviewFeedback;
import com.rag.edu.learning.dto.ReviewDtos.ReviewQueue;
import com.rag.edu.exam.entity.Mistake;
import com.rag.edu.exam.entity.Question;
import com.rag.edu.learning.entity.ReviewLog;
import com.rag.edu.exam.mapper.MistakeMapper;
import com.rag.edu.exam.mapper.QuestionMapper;
import com.rag.edu.learning.mapper.ReviewLogMapper;
import com.rag.edu.learning.service.review.ReviewScheduler;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 复习中心服务单测。
 *
 * <p>重点覆盖上一版设计缺失的三类场景(上一版"测试全绿但仍有 4 个 🔴"的根因):
 * 越权、AI 判分失败不回流、并发重复提交。</p>
 */
class ReviewServiceTest {

    private final MistakeMapper mistakeMapper = mock(MistakeMapper.class);
    private final ReviewLogMapper reviewLogMapper = mock(ReviewLogMapper.class);
    private final QuestionMapper questionMapper = mock(QuestionMapper.class);
    private final ReviewService service = new ReviewService(mistakeMapper, reviewLogMapper, questionMapper);

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 9, 10, 0);

    // ---- 到期队列 ----

    @Test
    void dueReturnsCardsWithOptionsAndCountsBySamePredicate() {
        when(mistakeMapper.selectCount(any())).thenReturn(3L);
        Mistake m = mistake(10L, 1L, 100L);
        when(mistakeMapper.selectList(any())).thenReturn(List.of(m));
        when(questionMapper.selectBatchIds(any())).thenReturn(List.of(choice(100L)));

        ReviewQueue queue = service.due(1L);

        assertEquals(3L, queue.dueCount());
        assertEquals(1, queue.items().size());
        ReviewCard card = queue.items().get(0);
        assertEquals(100L, card.questionId());
        assertEquals(List.of("A.甲", "B.乙"), card.options());
        assertEquals(ReviewScheduler.STATUS_DUE, card.status());
    }

    @Test
    void dueSkipsCardsWhoseQuestionNoLongerExists() {
        when(mistakeMapper.selectCount(any())).thenReturn(1L);
        when(mistakeMapper.selectList(any())).thenReturn(List.of(mistake(10L, 1L, 100L)));
        when(questionMapper.selectBatchIds(any())).thenReturn(List.of());

        ReviewQueue queue = service.due(1L);

        assertEquals(1L, queue.dueCount());
        assertTrue(queue.items().isEmpty());
    }

    // ---- 越权 ----

    @Test
    void revealRejectsOtherUsersMistake() {
        when(mistakeMapper.selectById(10L)).thenReturn(mistake(10L, 2L, 100L));

        BizException error = assertThrows(BizException.class, () -> service.reveal(1L, 10L));

        assertEquals(404, error.getCode());
        assertEquals("错题不存在", error.getMessage());
    }

    @Test
    void revealRejectsMissingMistake() {
        when(mistakeMapper.selectById(10L)).thenReturn(null);

        BizException error = assertThrows(BizException.class, () -> service.reveal(1L, 10L));

        assertEquals(404, error.getCode());
    }

    @Test
    void feedbackRejectsOtherUsersMistake() {
        when(mistakeMapper.selectById(10L)).thenReturn(mistake(10L, 2L, 100L));

        BizException error = assertThrows(BizException.class, () -> service.feedback(1L, 10L, true));

        assertEquals(404, error.getCode());
        verify(mistakeMapper, never()).claimReview(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                any(), anyInt(), any());
    }

    // ---- 并发重复提交 / 绕过间隔重复 ----

    @Test
    void feedbackFailsWhenQuestionIsNotDueOrWasAlreadyAdvancedByAnotherRequest() {
        Mistake m = due(10L, 1L, 100L, 1, 1);
        when(mistakeMapper.selectById(10L)).thenReturn(m);
        // 条件原子更新未命中:未到期、已掌握、或并发重复提交被抢先
        when(mistakeMapper.claimReview(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                any(), anyInt(), any())).thenReturn(0);

        BizException error = assertThrows(BizException.class, () -> service.feedback(1L, 10L, true));

        assertEquals("该错题当前无需复习,请刷新后重试", error.getMessage());
        // 未生效则不得留下作答日志,否则重复提交会污染掌握度历史
        verify(reviewLogMapper, never()).insert(any(ReviewLog.class));
    }

    @Test
    void feedbackPassesExpectedStateAsOptimisticLock() {
        Mistake m = due(10L, 1L, 100L, 1, 1);
        when(mistakeMapper.selectById(10L)).thenReturn(m);
        when(reviewLogMapper.selectList(any())).thenReturn(List.of());
        when(mistakeMapper.claimReview(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                any(), anyInt(), any())).thenReturn(1);

        service.feedback(1L, 10L, true);

        // 期望档位/连对数来自读到的状态:并发下只有一个请求能匹配成功
        verify(mistakeMapper).claimReview(eq(10L), eq(1L), eq(1), eq(1), eq(3), eq(2),
                any(), eq(0), any());
    }

    // ---- 自评调度 ----

    @Test
    void feedbackOnCorrectAdvancesStageAndWritesSelfLog() {
        Mistake m = due(10L, 1L, 100L, 1, 1);
        when(mistakeMapper.selectById(10L)).thenReturn(m);
        when(reviewLogMapper.selectList(any())).thenReturn(List.of());
        when(mistakeMapper.claimReview(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                any(), anyInt(), any())).thenReturn(1);

        ReviewFeedback fb = service.feedback(1L, 10L, true);

        assertEquals(3, fb.stage());      // 连对 2 次 → 跳 2 档
        assertEquals(2, fb.streak());
        assertFalse(fb.mastered());
        assertEquals(ReviewScheduler.STATUS_SCHEDULED, fb.status());

        ArgumentCaptor<ReviewLog> captor = ArgumentCaptor.forClass(ReviewLog.class);
        verify(reviewLogMapper).insert(captor.capture());
        assertEquals(ReviewLog.SOURCE_SELF, captor.getValue().getSource());
        assertEquals(1, captor.getValue().getCorrect());
        assertEquals(10L, captor.getValue().getMistakeId());
    }

    @Test
    void feedbackOnWrongResetsStageAndReschedulesShortly() {
        Mistake m = due(10L, 1L, 100L, 3, 2);
        when(mistakeMapper.selectById(10L)).thenReturn(m);
        when(reviewLogMapper.selectList(any())).thenReturn(List.of());
        when(mistakeMapper.claimReview(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                any(), anyInt(), any())).thenReturn(1);

        ReviewFeedback fb = service.feedback(1L, 10L, false);

        assertEquals(0, fb.stage());
        assertEquals(0, fb.streak());
        assertEquals(ReviewScheduler.STATUS_RETRYING, fb.status());
        assertTrue(fb.nextReviewTime().isAfter(LocalDateTime.now().minusSeconds(1)));
    }

    @Test
    void graduationIsBlockedWhenMasteryScoreIsTooLow() {
        // 已在顶格且答对 → 调度器提议毕业;但近 3 次是"错、对、对"(0.696 < 0.8),裁决否决
        Mistake m = due(10L, 1L, 100L, ReviewScheduler.MAX_STAGE, 4);
        when(mistakeMapper.selectById(10L)).thenReturn(m);
        when(reviewLogMapper.selectList(any())).thenReturn(List.of(
                logRow(true, 2), logRow(false, 1)));   // 查询按 id 倒序返回
        when(mistakeMapper.claimReview(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                any(), anyInt(), any())).thenReturn(1);

        ReviewFeedback fb = service.feedback(1L, 10L, true);

        assertFalse(fb.mastered());                       // 毕业被否决
        assertEquals(ReviewScheduler.MAX_STAGE, fb.stage());
        assertEquals(ReviewScheduler.STATUS_SCHEDULED, fb.status());  // 退回顶格 60 天后再复习
        verify(mistakeMapper).claimReview(eq(10L), eq(1L),
                eq(ReviewScheduler.MAX_STAGE), eq(4),
                eq(ReviewScheduler.MAX_STAGE), eq(5), any(), eq(0), any());
    }

    @Test
    void graduationSucceedsWhenMasteryScoreIsHighEnough() {
        Mistake m = due(10L, 1L, 100L, ReviewScheduler.MAX_STAGE, 4);
        when(mistakeMapper.selectById(10L)).thenReturn(m);
        when(reviewLogMapper.selectList(any())).thenReturn(List.of(
                logRow(true, 3), logRow(true, 2), logRow(true, 1)));
        when(mistakeMapper.claimReview(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(),
                any(), anyInt(), any())).thenReturn(1);

        ReviewFeedback fb = service.feedback(1L, 10L, true);

        assertTrue(fb.mastered());
        assertEquals(ReviewScheduler.STATUS_GRADUATED, fb.status());
        assertNull(fb.nextReviewTime());
    }

    // ---- 判分回流(onGraded) ----

    @Test
    void onGradedOnNewQuestionAnsweredCorrectlyChangesNothing() {
        when(mistakeMapper.selectOne(any())).thenReturn(null);

        service.onGraded(1L, 100L, true, NOW);

        verify(mistakeMapper, never()).upsertWrong(any(), any(), any(), any());
        verify(reviewLogMapper, never()).insert(any(ReviewLog.class));
    }

    @Test
    void onGradedWrongOnNewQuestionEnqueuesMistakeAndLogsExamAttempt() {
        Mistake created = mistake(10L, 1L, 100L);
        when(mistakeMapper.selectOne(any())).thenReturn(null, created);

        service.onGraded(1L, 100L, false, NOW);

        verify(mistakeMapper).upsertWrong(eq(1L), eq(100L), eq(NOW),
                eq(NOW.plusMinutes(ReviewScheduler.RETRY_DELAY_MINUTES)));
        ArgumentCaptor<ReviewLog> captor = ArgumentCaptor.forClass(ReviewLog.class);
        verify(reviewLogMapper).insert(captor.capture());
        assertEquals(ReviewLog.SOURCE_EXAM, captor.getValue().getSource());
        assertEquals(0, captor.getValue().getCorrect());
    }

    @Test
    void onGradedCorrectOnExistingMistakeAdvancesSchedule() {
        Mistake m = due(10L, 1L, 100L, 1, 1);
        m.setNextReviewTime(NOW.minusMinutes(1));
        when(mistakeMapper.selectOne(any())).thenReturn(m);
        when(reviewLogMapper.selectList(any())).thenReturn(List.of());

        service.onGraded(1L, 100L, true, NOW);

        verify(mistakeMapper).claimReview(eq(10L), eq(1L), eq(1), eq(1), eq(3), eq(2), any(), eq(0), eq(NOW));
        verify(mistakeMapper, never()).upsertWrong(any(), any(), any(), any());
    }

    @Test
    void onGradedWrongOnExistingMistakePullsItBackIntoQueue() {
        Mistake m = due(10L, 1L, 100L, 3, 2);
        when(mistakeMapper.selectOne(any())).thenReturn(m);

        service.onGraded(1L, 100L, false, NOW);

        // 再错即拉回队列:mastered 归 0、档位归零(wrong_count 由 SQL 自增)
        verify(mistakeMapper).upsertWrong(eq(1L), eq(100L), eq(NOW),
                eq(NOW.plusMinutes(ReviewScheduler.RETRY_DELAY_MINUTES)));
        verify(mistakeMapper, never()).claimReview(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(), any(), anyInt(), any());
    }

    @Test
    void onGradedCorrectOnAlreadyMasteredMistakeDoesNotUndoMastery() {
        Mistake m = mistake(10L, 1L, 100L);
        m.setMastered(1);
        m.setReviewStage(ReviewScheduler.MAX_STAGE);
        m.setStreak(4);
        when(mistakeMapper.selectOne(any())).thenReturn(m);

        service.onGraded(1L, 100L, true, NOW);

        // 已掌握后再答对:仍记一次作答历史,但不得因掌握度回落把已达成状态撤销
        verify(mistakeMapper, never()).claimReview(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(), any(), anyInt(), any());
        verify(reviewLogMapper).insert(any(ReviewLog.class));
    }

    @Test
    void correctExamBeforeDueOnlyLogsPerformanceAndCannotRushGraduation() {
        Mistake m = due(10L, 1L, 100L, ReviewScheduler.MAX_STAGE, 4);
        m.setNextReviewTime(NOW.plusDays(60));
        when(mistakeMapper.selectOne(any())).thenReturn(m);
        service.onGraded(1L, 100L, true, NOW);
        verify(mistakeMapper, never()).claimReview(any(), any(), anyInt(), anyInt(), anyInt(), anyInt(), any(), anyInt(), any());
        verify(reviewLogMapper).insert(any(ReviewLog.class));
    }

    // ---- 构造辅助 ----

    private static Mistake mistake(Long mistakeId, Long userId, Long questionId) {
        Mistake m = new Mistake();
        m.setMistakeId(mistakeId);
        m.setUserId(userId);
        m.setQuestionId(questionId);
        m.setWrongCount(1);
        m.setMastered(0);
        m.setReviewStage(0);
        m.setStreak(0);
        return m;
    }

    /** 一道已到期的错题 */
    private static Mistake due(Long mistakeId, Long userId, Long questionId, int stage, int streak) {
        Mistake m = mistake(mistakeId, userId, questionId);
        m.setReviewStage(stage);
        m.setStreak(streak);
        m.setNextReviewTime(LocalDateTime.now().minusMinutes(1));
        return m;
    }

    private static ReviewLog logRow(boolean correct, long id) {
        ReviewLog row = new ReviewLog();
        row.setReviewLogId(id);
        row.setCorrect(correct ? 1 : 0);
        return row;
    }

    private static Question choice(Long questionId) {
        Question q = new Question();
        q.setQuestionId(questionId);
        q.setQtype(0);
        q.setStem("题干");
        q.setOptions("[\"A.甲\",\"B.乙\"]");
        q.setAnswer("A");
        q.setAnalysis("解析");
        return q;
    }
}
