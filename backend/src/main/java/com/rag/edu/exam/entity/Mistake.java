package com.rag.edu.exam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 错题本表(兼复习队列:间隔重复调度状态落在此表)
 */
@Data
@TableName("mistake")
public class Mistake {

    @TableId(value = "mistake_id", type = IdType.AUTO)
    private Long mistakeId;

    private Long userId;

    private Long questionId;

    private Integer wrongCount;

    private LocalDateTime lastWrongTime;

    /** 0未掌握 1已掌握(由调度器裁决,亦可手动标记) */
    private Integer mastered;

    /** 间隔重复:当前档位(间隔表下标) */
    private Integer reviewStage;

    /** 间隔重复:连续答对次数(>=2 跳档) */
    private Integer streak;

    /** 下次复习到期时间(空=未排期) */
    private LocalDateTime nextReviewTime;

    /** 最近一次复习时间 */
    private LocalDateTime lastReviewTime;
}
