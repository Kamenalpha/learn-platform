package com.rag.edu.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 项目辅导模块 DTO
 */
public class ProjectDtos {

    /** 新建项目:题目 + 需求 */
    public record CreateReq(
            @NotBlank(message = "项目标题不能为空") @Size(max = 200, message = "项目标题不能超过200字") String projectTitle,
            String requirement) {
    }
}
