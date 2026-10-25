package com.rag.edu.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * AI 助手模块 DTO
 */
public class AssistantDtos {

    /** 保存/更新助手(含绑定课程) */
    public record AssistantSaveReq(
            Long assistantId,
            @NotBlank(message = "助手名称不能为空") @Size(max = 100, message = "助手名称不能超过100字") String name,
            String avatar,
            String systemPrompt,
            String model,
            Double temperature,
            String style,
            Integer contextRounds,
            Integer withReference,
            Integer scopeType,
            List<Long> courseIds) {
    }

    /** 助手视图(含绑定课程id) */
    public record AssistantVO(
            Long assistantId,
            String name,
            String avatar,
            String systemPrompt,
            String model,
            Double temperature,
            String style,
            Integer contextRounds,
            Integer withReference,
            Integer scopeType,
            List<Long> courseIds) {
    }
}
