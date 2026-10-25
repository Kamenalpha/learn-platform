package com.rag.edu.exam.controller;

import com.rag.edu.common.Result;
import com.rag.edu.common.UserContext;
import com.rag.edu.exam.dto.QuestionDtos.GenerateReq;
import com.rag.edu.exam.dto.QuestionDtos.GradeReq;
import com.rag.edu.exam.service.ExamPracticeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 出题模拟接口:自动出题 / 试卷 / 交卷判分 / 错题本.
 */
@RestController
@RequestMapping("/api/exam")
@RequiredArgsConstructor
public class ExamController {

    private final ExamPracticeService examPracticeService;

    @PostMapping("/generate")
    public Result<Map<String, Object>> generate(@Valid @RequestBody GenerateReq req) {
        return Result.ok(examPracticeService.generate(UserContext.userId(), req));
    }

    @GetMapping("/paper/{paperId}")
    public Result<Map<String, Object>> paperDetail(@PathVariable Long paperId) {
        return Result.ok(examPracticeService.paperDetail(paperId, UserContext.userId()));
    }

    @PostMapping("/paper/{paperId}/start")
    public Result<Map<String, Object>> start(@PathVariable Long paperId) {
        return Result.ok(examPracticeService.start(UserContext.userId(), paperId));
    }

    @PostMapping("/submit")
    public Result<Map<String, Object>> submit(@Valid @RequestBody GradeReq req) {
        return Result.ok(examPracticeService.grade(UserContext.userId(), req));
    }

    @GetMapping("/exams")
    public Result<List<Map<String, Object>>> exams() {
        return Result.ok(examPracticeService.listExams(UserContext.userId()));
    }

    @GetMapping("/exams/{examId}")
    public Result<Map<String, Object>> result(@PathVariable Long examId) {
        return Result.ok(examPracticeService.examResult(examId, UserContext.userId()));
    }

    @PostMapping("/exams/{examId}/retry")
    public Result<Map<String, Object>> retry(@PathVariable Long examId) {
        return Result.ok(examPracticeService.retryGrading(UserContext.userId(), examId));
    }

    @GetMapping("/mistakes")
    public Result<List<Map<String, Object>>> mistakes() {
        return Result.ok(examPracticeService.mistakes(UserContext.userId()));
    }

    @PostMapping("/mistakes/{mistakeId}/master")
    public Result<Void> master(@PathVariable Long mistakeId) {
        examPracticeService.masterMistake(UserContext.userId(), mistakeId);
        return Result.ok();
    }

    /** 错题变式训练:按错题生成同考点变式题并自动组轻量练习卷 */
    @PostMapping("/mistakes/{mistakeId}/variants")
    public Result<Map<String, Object>> generateVariants(@PathVariable Long mistakeId) {
        return Result.ok(examPracticeService.generateVariants(UserContext.userId(), mistakeId));
    }
}
