package com.rag.edu.community.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 社区模块 DTO
 */
public class CommunityDtos {

    /** 发帖/提问 */
    public record CreatReq(
            @NotBlank(message = "标题不能为空") @Size(max = 200, message = "标题不能超过200字") String title,
            @NotBlank(message = "内容不能为空") String content,
            Integer type, Long courseId, Long kpId) {
    }

    /** 回答/评论内容 */
    public record ReplyReq(
            @NotBlank(message = "内容不能为空") String content,
            Long answerId) {
    }
}
