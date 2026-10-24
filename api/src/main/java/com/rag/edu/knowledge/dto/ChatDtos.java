package com.rag.edu.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 智能问答模块 DTO
 */
public class ChatDtos {

    public record AskReq(
            @NotBlank(message = "会话ID不能为空") @Size(max = 64, message = "会话ID不能超过64个字符") String sessionId,
            @NotBlank(message = "问题不能为空") String question,
            Long assistantId,
            @Positive(message = "课程ID必须为正整数") Long courseId) {
    }

    /** 引用来源:可溯源到文档与页码 */
    public record Source(Long docId, String docTitle, Integer page, Long chunkId, Double score, String snippet) {
    }

    public record AskResp(Long recordId, String answer, List<Source> references, long elapsedMs) {
    }

    public record SessionVO(String sessionId, String lastQuestion, String lastTime, Long msgCount) {
    }
}
