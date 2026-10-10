package com.rag.edu.learning.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 复习中心模块 DTO
 */
public class ReviewDtos {

    /**
     * 复习卡:刻意不含 answer/analysis——先回忆再揭晓,
     * 答案只由 /reveal 单独下发(与试卷详情不暴露答案同一约定)。
     */
    public record ReviewCard(
            Long mistakeId, Long questionId, Integer qtype, String stem,
            List<String> options, Integer wrongCount,
            String status, Integer stage, LocalDateTime nextReviewTime) {
    }

    /** 到期队列:dueCount 与 items 用同一筛选条件,避免"显示 3 题却只列 1 题"。 */
    public record ReviewQueue(long dueCount, List<ReviewCard> items) {
    }

    /** 揭晓:题干 + 选项 + 参考答案 + 解析 */
    public record ReviewReveal(
            Long mistakeId, Long questionId, Integer qtype, String stem,
            List<String> options, String answer, String analysis, String status) {
    }

    /** 自评后的新调度状态 */
    public record ReviewFeedback(
            String status, Integer stage, Integer streak,
            LocalDateTime nextReviewTime, boolean mastered) {
    }
}
