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
 * 章节表(支持章->节两级)
 */
@Data
@TableName("chapter")
public class Chapter {

    @TableId(value = "chapter_id", type = IdType.AUTO)
    private Long chapterId;

    @NotNull(message = "所属课程不能为空")
    private Long courseId;

    /** 父章节ID(章下可再分节),顶层为NULL */
    private Long parentId;

    @NotBlank(message = "章节名称不能为空")
    @Size(max = 100, message = "章节名称不能超过100字")
    private String chapterName;

    private Integer orderNum;

    private LocalDateTime createTime;
}
