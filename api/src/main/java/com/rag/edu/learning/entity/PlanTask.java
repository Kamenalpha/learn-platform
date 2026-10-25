package com.rag.edu.learning.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 计划任务表(可关联课程/章节/知识点)
 */
@Data
@TableName("plan_task")
public class PlanTask {

    @TableId(value = "task_id", type = IdType.AUTO)
    private Long taskId;

    /** addTask 时由路径参数覆写,校验不加必填 */
    private Long planId;

    private Long courseId;

    private Long chapterId;

    private Long kpId;

    @NotBlank(message = "任务标题不能为空")
    @Size(max = 200, message = "任务标题不能超过200字")
    private String title;

    private LocalDate planDate;

    /** 是否完成:0否 1是 */
    private Integer done;

    /** 是否提醒:0否 1是 */
    private Integer reminder;

    private LocalDateTime createTime;
}
