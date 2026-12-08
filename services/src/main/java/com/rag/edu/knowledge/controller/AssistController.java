package com.rag.edu.knowledge.controller;

import com.rag.edu.common.Result;
import com.rag.edu.common.UserContext;
import com.rag.edu.knowledge.dto.KbDtos.GraphData;
import com.rag.edu.knowledge.service.rag.GraphService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 学习辅助接口:知识图谱
 */
@RestController
@RequestMapping("/api/assist")
@RequiredArgsConstructor
public class AssistController {

    private final GraphService graphService;

    /** 知识图谱(courseId 必填;refresh=true 强制重建缓存) */
    @GetMapping("/graph")
    public Result<GraphData> graph(@RequestParam Long courseId,
                                   @RequestParam(defaultValue = "false") boolean refresh) {
        return Result.ok(graphService.build(courseId, UserContext.userId(), refresh));
    }
}
