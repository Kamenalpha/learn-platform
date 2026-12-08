package com.rag.edu.knowledge.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rag.edu.common.Result;
import com.rag.edu.course.entity.Course;
import com.rag.edu.course.entity.Subject;
import com.rag.edu.system.entity.SysUser;
import com.rag.edu.course.mapper.CourseMapper;
import com.rag.edu.course.mapper.SubjectMapper;
import com.rag.edu.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 公开内容接口(游客可访问,/api/public/** 在 WebConfig 白名单中):
 * 公开课程来源于用户创建并自主公开,且须经管理员审核通过(visibility=1 且 audit_status=1),
 * 前端展示时须标注创建者与版权声明("如若侵权,可联系删除")。
 * 资料不做公开流转,游客只能浏览课程元信息。
 */
@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicController {

    private final CourseMapper courseMapper;
    private final SubjectMapper subjectMapper;
    private final SysUserMapper userMapper;

    /** 公开课程列表(含学科名/创建者) */
    @GetMapping("/courses")
    public Result<List<Map<String, Object>>> courses() {
        List<Course> courses = courseMapper.selectList(new LambdaQueryWrapper<Course>()
                .eq(Course::getVisibility, 1)
                .eq(Course::getAuditStatus, 1)
                .orderByDesc(Course::getCreateTime)
                .last("LIMIT 60"));

        Map<Long, String> subjectNames = subjectMapper.selectList(null).stream()
                .collect(Collectors.toMap(Subject::getSubjectId, Subject::getSubjectName, (a, b) -> a));
        Map<Long, String> nicknames = nicknamesOf(
                courses.stream().map(Course::getOwnerId).filter(Objects::nonNull).collect(Collectors.toSet()));

        return Result.ok(courses.stream().map(c -> {
            Map<String, Object> m = new HashMap<>();
            m.put("courseId", c.getCourseId());
            m.put("courseName", c.getCourseName());
            m.put("description", c.getDescription());
            m.put("subjectName", subjectNames.getOrDefault(c.getSubjectId(), "综合"));
            m.put("ownerName", nicknames.getOrDefault(c.getOwnerId(), "平台用户"));
            m.put("createTime", c.getCreateTime());
            return m;
        }).collect(Collectors.toList()));
    }

    private Map<Long, String> nicknamesOf(Set<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(SysUser::getUserId,
                        u -> u.getNickname() == null || u.getNickname().isBlank()
                                ? u.getUsername() : u.getNickname(), (a, b) -> a));
    }
}
