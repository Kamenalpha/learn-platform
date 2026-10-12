package com.rag.edu.learning.controller;

import com.rag.edu.common.BizException;
import com.rag.edu.common.Result;
import com.rag.edu.common.UserContext;
import com.rag.edu.learning.dto.ReviewDtos.ReviewFeedback;
import com.rag.edu.learning.dto.ReviewDtos.ReviewQueue;
import com.rag.edu.learning.dto.ReviewDtos.ReviewReveal;
import com.rag.edu.learning.service.ReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 复习中心接口:到期队列 / 揭晓答案 / 自评调度.
 * 命名与"内容审核"(admin/Review.vue、review_record 表)区分:本模块是错题的间隔重复复习。
 */
@RestController
@RequestMapping("/api/review")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    /** 到期复习队列(不含答案) */
    @GetMapping("/due")
    public Result<ReviewQueue> due() {
        return Result.ok(reviewService.due(UserContext.userId()));
    }

    /** 揭晓答案与解析 */
    @GetMapping("/{mistakeId}/reveal")
    public Result<ReviewReveal> reveal(@PathVariable Long mistakeId) {
        return Result.ok(reviewService.reveal(UserContext.userId(), mistakeId));
    }

    /**
     * 复习自评:correct=true 想起来 / false 没想起来。
     * 参数按可空接收再显式校验:缺参走 400 业务错误,而不是落到全局兜底变成 500「系统繁忙」。
     */
    @PostMapping("/{mistakeId}/feedback")
    public Result<ReviewFeedback> feedback(@PathVariable Long mistakeId,
                                           @RequestParam(required = false) Boolean correct) {
        if (correct == null) {
            throw new BizException("缺少自评结果(correct)");
        }
        return Result.ok(reviewService.feedback(UserContext.userId(), mistakeId, correct));
    }
}
