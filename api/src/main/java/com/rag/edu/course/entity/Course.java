package com.rag.edu.course.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 课程表
 */
@Data
@TableName("course")
public class Course {

    @TableId(value = "course_id", type = IdType.AUTO)
    private Long courseId;

    @NotNull(message = "所属学科不能为空")
    private Long subjectId;

    /** 创建人ID */
    private Long ownerId;

    @NotBlank(message = "课程名称不能为空")
    @Size(max = 100, message = "课程名称不能超过100字")
    private String courseName;

    @Size(max = 500, message = "课程简介不能超过500字")
    private String description;

    /** 可见性:0私有 1公开(审核) 2分享 */
    private Integer visibility;

    /** 审核状态:0待审 1通过 2驳回 */
    private Integer auditStatus;

    private LocalDateTime createTime;
}
