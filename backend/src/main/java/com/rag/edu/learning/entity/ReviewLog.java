package com.rag.edu.learning.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 复习作答日志表:复习自评与考试判分的统一作答历史。
 * 是掌握度评分的唯一历史来源,同时供复习完成率/二次答对率统计与"为何判已掌握"审计。
 */
@Data
@TableName("review_log")
public class ReviewLog {

    /** 来源:复习自评 */
    public static final int SOURCE_SELF = 0;
    /** 来源:考试判分 */
    public static final int SOURCE_EXAM = 1;

    @TableId(value = "review_log_id", type = IdType.AUTO)
    private Long reviewLogId;

    private Long mistakeId;

    private Long userId;

    /** 0 复习自评 1 考试判分 */
    private Integer source;

    /** 0否 1是 */
    private Integer correct;

    private LocalDateTime createTime;
}
