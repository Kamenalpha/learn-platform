package com.rag.edu.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.rag.edu.entity.Mistake;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

public interface MistakeMapper extends BaseMapper<Mistake> {

    /**
     * 判分回流:答错入库。一条语句完成"新错题插入"与"已有错题再错拉回队列",
     * 靠唯一键 uk_user_question 原子完成,避免先查后插在并发下撞唯一键。
     * {@code mastered = 0} 是关键:手动标记过已掌握的题再错也要拉回复习队列。
     */
    @Insert("""
            INSERT INTO mistake (user_id, question_id, wrong_count, last_wrong_time, mastered,
                                 review_stage, streak, next_review_time, last_review_time)
            VALUES (#{userId}, #{questionId}, 1, #{now}, 0, 0, 0, #{nextReviewTime}, #{now})
            ON DUPLICATE KEY UPDATE
              wrong_count      = wrong_count + 1,
              last_wrong_time  = VALUES(last_wrong_time),
              mastered         = 0,
              review_stage     = 0,
              streak           = 0,
              next_review_time = VALUES(next_review_time),
              last_review_time = VALUES(last_review_time)
            """)
    int upsertWrong(@Param("userId") Long userId, @Param("questionId") Long questionId,
                    @Param("now") LocalDateTime now, @Param("nextReviewTime") LocalDateTime nextReviewTime);

    /**
     * 按 mistake_id 写回调度状态。
     * 用显式 UPDATE 而非 {@code updateById}:后者默认跳过 null 字段,
     * 而毕业时正需要把 next_review_time 写成 null。
     */
    @Update("""
            UPDATE mistake
               SET review_stage = #{stage}, streak = #{streak},
                   next_review_time = #{nextReviewTime}, last_review_time = #{now},
                   mastered = #{mastered}
             WHERE mistake_id = #{mistakeId} AND user_id = #{userId}
            """)
    int applySchedule(@Param("mistakeId") Long mistakeId, @Param("userId") Long userId,
                      @Param("stage") int stage, @Param("streak") int streak,
                      @Param("nextReviewTime") LocalDateTime nextReviewTime,
                      @Param("mastered") int mastered, @Param("now") LocalDateTime now);

    /**
     * 手动标记已掌握:带 user_id 条件的原子更新,返回 0 表示错题不存在或不属于该用户。
     * 同时清空 next_review_time——已掌握的题不应再出现在到期队列。
     */
    @Update("""
            UPDATE mistake
               SET mastered = 1, next_review_time = NULL
             WHERE mistake_id = #{mistakeId} AND user_id = #{userId}
            """)
    int markMastered(@Param("mistakeId") Long mistakeId, @Param("userId") Long userId);

    /**
     * 复习自评的条件原子推进。返回 1 表示本次调用生效。
     *
     * <p>WHERE 里同时承担三件事,缺一即出问题:
     * <ul>
     *   <li>{@code user_id} 归属校验(越权改不到他人数据);</li>
     *   <li>{@code mastered = 0} 已掌握的题不再参与复习;</li>
     *   <li>{@code next_review_time <= now} 必须真的到期——否则连点两次可绕过间隔重复刷成已掌握;</li>
     *   <li>{@code review_stage / streak} 期望值 = 乐观锁,并发重复提交只有一个能生效。</li>
     * </ul>
     * 返回 0 时调用方无法区分"未到期"与"并发被抢先",统一提示刷新重试。
     */
    @Update("""
            UPDATE mistake
               SET review_stage = #{stage}, streak = #{streak},
                   next_review_time = #{nextReviewTime}, last_review_time = #{now},
                   mastered = #{mastered}
             WHERE mistake_id = #{mistakeId} AND user_id = #{userId}
               AND mastered = 0
               AND review_stage = #{expectedStage} AND streak = #{expectedStreak}
               AND (next_review_time IS NULL OR next_review_time <= #{now})
            """)
    int claimReview(@Param("mistakeId") Long mistakeId, @Param("userId") Long userId,
                    @Param("expectedStage") int expectedStage, @Param("expectedStreak") int expectedStreak,
                    @Param("stage") int stage, @Param("streak") int streak,
                    @Param("nextReviewTime") LocalDateTime nextReviewTime,
                    @Param("mastered") int mastered, @Param("now") LocalDateTime now);
}
