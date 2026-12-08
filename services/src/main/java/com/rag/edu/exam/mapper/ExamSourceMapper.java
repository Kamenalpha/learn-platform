package com.rag.edu.exam.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 出题素材查询(无需实体)
 */
public interface ExamSourceMapper {

    /** 某课程(可选限定到某资料)的已解析分块内容;仅归属者本人资料 */
    @Select("""
            <script>
            SELECT ch.content, ch.resource_id, ch.page_num
            FROM doc_chunk ch JOIN resource r ON r.resource_id = ch.resource_id
            WHERE r.course_id = #{courseId}
              AND r.user_id = #{userId}
            <if test="resourceId != null"> AND ch.resource_id = #{resourceId} </if>
            ORDER BY ch.resource_id, ch.chunk_index
            LIMIT #{limit}
            </script>
            """)
    List<Map<String, Object>> courseChunks(@Param("userId") Long userId,
                                           @Param("courseId") Long courseId,
                                           @Param("resourceId") Long resourceId,
                                           @Param("limit") int limit);
}
