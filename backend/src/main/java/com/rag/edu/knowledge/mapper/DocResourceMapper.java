package com.rag.edu.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.rag.edu.knowledge.entity.DocResource;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

public interface DocResourceMapper extends BaseMapper<DocResource> {

    @Update("""
            UPDATE resource SET chunk_count = #{count}, parse_status = 1, fail_reason = NULL,
                                vector_generation = #{generation}
            WHERE resource_id = #{resourceId}
            """)
    int activateGeneration(@Param("resourceId") Long resourceId, @Param("count") int count,
                           @Param("generation") String generation);

    @Update("UPDATE resource SET parse_status = #{status}, fail_reason = #{reason} WHERE resource_id = #{resourceId}")
    int markIngestFailed(@Param("resourceId") Long resourceId, @Param("status") int status, @Param("reason") String reason);

    @Update("UPDATE resource SET visibility = #{visibility}, audit_status = 0 WHERE resource_id = #{resourceId}")
    int setVisibility(@Param("resourceId") Long resourceId, @Param("visibility") int visibility);

    /** 各课程资料数量统计 */
    @Select("""
            SELECT c.course_name AS name, COUNT(r.resource_id) AS value
            FROM course c LEFT JOIN resource r ON r.course_id = c.course_id
            GROUP BY c.course_id, c.course_name ORDER BY c.course_id
            """)
    List<Map<String, Object>> countByCourse();
}
