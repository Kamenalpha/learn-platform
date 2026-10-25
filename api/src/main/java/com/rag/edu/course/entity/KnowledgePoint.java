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
 * 知识点表(四级分类叶子)
 */
@Data
@TableName("knowledge_point")
public class KnowledgePoint {

    @TableId(value = "kp_id", type = IdType.AUTO)
    private Long kpId;

    @NotNull(message = "所属章节不能为空")
    private Long chapterId;

    @NotBlank(message = "知识点名称不能为空")
    @Size(max = 200, message = "知识点名称不能超过200字")
    private String kpName;

    private String description;

    private Integer orderNum;

    private LocalDateTime createTime;
}
