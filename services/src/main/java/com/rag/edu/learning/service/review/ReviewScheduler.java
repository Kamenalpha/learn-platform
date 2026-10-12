package com.rag.edu.learning.service.review;

import java.time.LocalDateTime;

/**
 * 间隔重复调度器:纯函数,无状态、无副作用、无外部依赖。
 * 输入"当前调度状态 + 本次结果",输出"新调度状态",因此可完整单测。
 *
 * <p>规则:
 * <ul>
 *   <li>间隔表 {@link #INTERVAL_DAYS} 下标即档位;答对升档,连对 2 次升 2 档,答错归零。</li>
 *   <li>答错不按间隔表排期,而是 {@link #RETRY_DELAY_MINUTES} 分钟后短期重排——
 *       若沿用"归零当天再排",该题当天会永远回到队列、到期数不收敛。</li>
 *   <li>顶格后再次答对才提议毕业(不是"一到顶格就算掌握"),否则间隔表最后一档永不生效。</li>
 *   <li>是否真的毕业由掌握度裁决({@link MasteryScorer})复核,本类只提议。</li>
 * </ul>
 */
public final class ReviewScheduler {

    /** 间隔表(天),下标即档位。 */
    public static final int[] INTERVAL_DAYS = {0, 1, 3, 7, 14, 30, 60};

    /** 最高档位。 */
    public static final int MAX_STAGE = INTERVAL_DAYS.length - 1;

    /** 答错后的短期重排间隔(分钟)。 */
    public static final int RETRY_DELAY_MINUTES = 10;

    /** 连续答对达到此数即跳 2 档。 */
    public static final int STREAK_TO_SKIP = 2;

    /** 复习状态:待复习(已到期或未排期) */
    public static final String STATUS_DUE = "due";
    /** 复习状态:巩固中(刚答错,处于短期重排) */
    public static final String STATUS_RETRYING = "retrying";
    /** 复习状态:已排期(答对晋级,等待长间隔) */
    public static final String STATUS_SCHEDULED = "scheduled";
    /** 复习状态:已掌握 */
    public static final String STATUS_GRADUATED = "graduated";

    private ReviewScheduler() {
    }

    /** 调度状态。{@code mastered=true} 表示"提议毕业",由掌握度裁决复核后才落库。 */
    public record State(int stage, int streak, LocalDateTime nextReviewTime, boolean mastered) {
    }

    /** 新错题入队:档位 0、未连对,{@link #RETRY_DELAY_MINUTES} 分钟后首次复习。 */
    public static State initial(LocalDateTime now) {
        return new State(0, 0, now.plusMinutes(RETRY_DELAY_MINUTES), false);
    }

    /**
     * 答对:升档排期;若已在顶格,则提议毕业(不排期)。
     * 连对达到 {@link #STREAK_TO_SKIP} 次升 2 档,否则升 1 档。
     */
    public static State onCorrect(State current, LocalDateTime now) {
        State s = normalize(current);
        int streak = s.streak() + 1;
        if (s.stage() >= MAX_STAGE) {
            return new State(MAX_STAGE, streak, null, true);
        }
        int step = streak >= STREAK_TO_SKIP ? 2 : 1;
        int stage = Math.min(s.stage() + step, MAX_STAGE);
        return new State(stage, streak, now.plusDays(INTERVAL_DAYS[stage]), false);
    }

    /** 答错:档位与连对归零,{@link #RETRY_DELAY_MINUTES} 分钟后重排。 */
    public static State onWrong(State current, LocalDateTime now) {
        return new State(0, 0, now.plusMinutes(RETRY_DELAY_MINUTES), false);
    }

    /**
     * 掌握度裁决未通过时,把"提议毕业"退回为顶格待复习状态。
     * 单独成方法是为了让调用方显式表达"提议被否决"这一分支,而不是就地改字段。
     */
    public static State deferGraduation(State proposed, LocalDateTime now) {
        return new State(MAX_STAGE, proposed.streak(), now.plusDays(INTERVAL_DAYS[MAX_STAGE]), false);
    }

    /**
     * 复习状态(派生值,不落库)。
     * 刻意不存成一列:四个状态都能由 mastered/next_review_time/streak 唯一推出,
     * 存起来等于制造第二个事实来源,一旦漏更新就与真实调度状态静默失配。
     */
    public static String status(boolean mastered, int streak, LocalDateTime nextReviewTime, LocalDateTime now) {
        if (mastered) {
            return STATUS_GRADUATED;
        }
        if (nextReviewTime == null || !nextReviewTime.isAfter(now)) {
            return STATUS_DUE;
        }
        return streak == 0 ? STATUS_RETRYING : STATUS_SCHEDULED;
    }

    private static State normalize(State s) {
        if (s == null) {
            return new State(0, 0, null, false);
        }
        return new State(clampStage(s.stage()), Math.max(0, s.streak()), s.nextReviewTime(), s.mastered());
    }

    private static int clampStage(int stage) {
        return Math.max(0, Math.min(stage, MAX_STAGE));
    }
}
