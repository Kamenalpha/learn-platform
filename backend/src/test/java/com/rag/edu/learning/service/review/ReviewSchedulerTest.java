package com.rag.edu.learning.service.review;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 间隔重复调度器单测:纯函数,覆盖升档/跳档/顶格/退档/短期重排/边界 clamp 全分支。
 */
class ReviewSchedulerTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 9, 10, 0);

    @Test
    void newMistakeIsScheduledForShortRetryInsteadOfToday() {
        ReviewScheduler.State s = ReviewScheduler.initial(NOW);

        assertEquals(0, s.stage());
        assertEquals(0, s.streak());
        assertEquals(NOW.plusMinutes(10), s.nextReviewTime());
        assertFalse(s.mastered());
    }

    @Test
    void correctAnswerAdvancesOneStageWhenStreakBelowSkipThreshold() {
        ReviewScheduler.State s = ReviewScheduler.onCorrect(new ReviewScheduler.State(0, 0, NOW, false), NOW);

        assertEquals(1, s.stage());          // 首答对:连对 1 次,升 1 档
        assertEquals(1, s.streak());
        assertEquals(NOW.plusDays(1), s.nextReviewTime());
        assertFalse(s.mastered());
    }

    @Test
    void twoConsecutiveCorrectAnswersSkipTwoStages() {
        ReviewScheduler.State s = ReviewScheduler.onCorrect(new ReviewScheduler.State(1, 1, NOW, false), NOW);

        assertEquals(3, s.stage());          // 连对 2 次 → 跳 2 档(1 → 3)
        assertEquals(2, s.streak());
        assertEquals(NOW.plusDays(7), s.nextReviewTime());
    }

    @Test
    void lastIntervalIsActuallyUsedBeforeGraduation() {
        // 回归:上一版设计"一到顶格即判掌握",使间隔表最后一档(60 天)永不生效。
        // 正确行为:升到顶格时按 60 天排期,再答对一次才提议毕业。
        ReviewScheduler.State s = new ReviewScheduler.State(5, 3, NOW, false);

        ReviewScheduler.State reachedTop = ReviewScheduler.onCorrect(s, NOW);
        assertEquals(ReviewScheduler.MAX_STAGE, reachedTop.stage());
        assertEquals(NOW.plusDays(60), reachedTop.nextReviewTime());
        assertFalse(reachedTop.mastered());

        ReviewScheduler.State graduated = ReviewScheduler.onCorrect(reachedTop, NOW);
        assertTrue(graduated.mastered());
        assertNull(graduated.nextReviewTime());
    }

    @Test
    void stageIsClampedAtMaxEvenWhenSkipping() {
        ReviewScheduler.State s = ReviewScheduler.onCorrect(new ReviewScheduler.State(5, 5, NOW, false), NOW);

        assertEquals(ReviewScheduler.MAX_STAGE, s.stage());
    }

    @Test
    void wrongAnswerResetsStageAndReschedulesTenMinutesLater() {
        ReviewScheduler.State s = ReviewScheduler.onWrong(new ReviewScheduler.State(4, 3, NOW, false), NOW);

        assertEquals(0, s.stage());
        assertEquals(0, s.streak());
        assertEquals(NOW.plusMinutes(10), s.nextReviewTime());
        assertFalse(s.mastered());
    }

    @Test
    void rejectedGraduationFallsBackToLongestInterval() {
        ReviewScheduler.State proposed = new ReviewScheduler.State(ReviewScheduler.MAX_STAGE, 4, null, true);

        ReviewScheduler.State deferred = ReviewScheduler.deferGraduation(proposed, NOW);

        assertEquals(ReviewScheduler.MAX_STAGE, deferred.stage());
        assertEquals(NOW.plusDays(60), deferred.nextReviewTime());
        assertFalse(deferred.mastered());
    }

    @Test
    void nullStateIsTreatedAsFresh() {
        ReviewScheduler.State s = ReviewScheduler.onCorrect(null, NOW);

        assertEquals(1, s.stage());
        assertFalse(s.mastered());
    }

    @Test
    void statusIsDerivedFromScheduleState() {
        assertEquals(ReviewScheduler.STATUS_GRADUATED,
                ReviewScheduler.status(true, 0, null, NOW));
        assertEquals(ReviewScheduler.STATUS_DUE,
                ReviewScheduler.status(false, 0, NOW.minusSeconds(1), NOW));
        // 未排期(迁移前的老错题)视为待复习,否则永远不会被复习到
        assertEquals(ReviewScheduler.STATUS_DUE,
                ReviewScheduler.status(false, 0, null, NOW));
        // 刚答错:短期重排中,尚未到期 → 巩固中
        assertEquals(ReviewScheduler.STATUS_RETRYING,
                ReviewScheduler.status(false, 0, NOW.plusMinutes(10), NOW));
        // 答对晋级:长间隔等待中
        assertEquals(ReviewScheduler.STATUS_SCHEDULED,
                ReviewScheduler.status(false, 2, NOW.plusDays(7), NOW));
    }
}
