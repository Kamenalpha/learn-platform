package com.rag.edu.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.rag.edu.exam.entity.ExamRecord;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

public interface ExamRecordMapper extends BaseMapper<ExamRecord> {

    @Update("""
            UPDATE exam_record SET status = #{status}, end_time = #{endTime}
            WHERE exam_id = #{examId} AND user_id = #{userId} AND status = 0
            """)
    int claim(@Param("examId") Long examId, @Param("userId") Long userId,
              @Param("status") int status, @Param("endTime") LocalDateTime endTime);

    @Update("""
            UPDATE exam_record SET status = 3, end_time = #{endTime},
                   grading_token = #{token}, grading_until = #{until}
            WHERE exam_id = #{examId} AND user_id = #{userId} AND status = 0
            """)
    int beginGrading(@Param("examId") Long examId, @Param("userId") Long userId,
                     @Param("endTime") LocalDateTime endTime, @Param("token") String token,
                     @Param("until") LocalDateTime until);

    @Update("""
            UPDATE exam_record SET status = 3, grading_token = #{token}, grading_until = #{until}
            WHERE exam_id = #{examId} AND user_id = #{userId} AND status IN (1, 3)
              AND (grading_until IS NULL OR grading_until <= #{now})
              AND (status = 3 OR EXISTS (SELECT 1 FROM exam_answer a WHERE a.exam_id = exam_record.exam_id
                                          AND a.is_correct IS NULL AND a.ai_score IS NULL))
            """)
    int resumeGrading(@Param("examId") Long examId, @Param("userId") Long userId,
                      @Param("token") String token, @Param("until") LocalDateTime until,
                      @Param("now") LocalDateTime now);

    @Update("""
            UPDATE exam_record SET status = 1, score = #{score}, grading_token = NULL, grading_until = NULL
            WHERE exam_id = #{examId} AND user_id = #{userId} AND status = 3 AND grading_token = #{token}
            """)
    int finishGrading(@Param("examId") Long examId, @Param("userId") Long userId,
                      @Param("token") String token, @Param("score") double score);

    @Update("""
            UPDATE exam_record SET grading_until = NULL
            WHERE exam_id = #{examId} AND user_id = #{userId} AND status = 3 AND grading_token = #{token}
            """)
    int releaseGrading(@Param("examId") Long examId, @Param("userId") Long userId, @Param("token") String token);

    @Update("""
            UPDATE exam_record SET grading_until = #{until}
            WHERE exam_id = #{examId} AND user_id = #{userId} AND status = 3 AND grading_token = #{token}
            """)
    int renewGrading(@Param("examId") Long examId, @Param("userId") Long userId,
                     @Param("token") String token, @Param("until") LocalDateTime until);
}
