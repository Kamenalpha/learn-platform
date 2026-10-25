package com.rag.edu.course.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学科表(四级分类顶层)
 */
@Data
@TableName("subject")
public class Subject {

    @TableId(value = "subject_id", type = IdType.AUTO)
    private Long subjectId;

    @NotBlank(message = "学科名称不能为空")
    @Size(max = 100, message = "学科名称不能超过100字")
    private String subjectName;

    @Size(max = 500, message = "学科简介不能超过500字")
    private String description;

    private LocalDateTime createTime;
}
