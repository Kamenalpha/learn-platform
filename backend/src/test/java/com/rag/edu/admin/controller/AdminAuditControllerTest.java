package com.rag.edu.admin.controller;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.rag.edu.common.BizException;
import com.rag.edu.common.Result;
import com.rag.edu.course.entity.Course;
import com.rag.edu.knowledge.entity.DocResource;
import com.rag.edu.community.entity.Post;
import com.rag.edu.course.mapper.CourseMapper;
import com.rag.edu.knowledge.mapper.DocResourceMapper;
import com.rag.edu.community.mapper.PostMapper;
import com.rag.edu.course.mapper.SubjectMapper;
import com.rag.edu.system.mapper.SysUserMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 审核模块测试:课程/教材/社区帖三类审核决定,含非法动作拒绝与待审列表.
 */
class AdminAuditControllerTest {

    private final CourseMapper courseMapper = mock(CourseMapper.class);
    private final DocResourceMapper resourceMapper = mock(DocResourceMapper.class);
    private final PostMapper postMapper = mock(PostMapper.class);
    private final AdminAuditController controller = new AdminAuditController(
            courseMapper, resourceMapper, mock(SubjectMapper.class), mock(SysUserMapper.class), postMapper);

    @BeforeAll
    static void initTableInfo() {
        for (Class<?> type : List.of(Course.class, DocResource.class, Post.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), type);
        }
    }

    @Test
    void decideCourseApproveSetsStatus1() {
        when(courseMapper.update(isNull(), any())).thenReturn(1);

        controller.decideCourse(10L, "approve");

        ArgumentCaptor<LambdaUpdateWrapper<Course>> update = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(courseMapper).update(isNull(), update.capture());
        assertAuditOnly(update.getValue(), "course_id", 10L, 1);
        assertTrue(update.getValue().getSqlSegment().contains("visibility"));
    }

    @Test
    void decideCourseRejectSetsStatus2() {
        when(courseMapper.update(isNull(), any())).thenReturn(1);

        controller.decideCourse(10L, "reject");

        ArgumentCaptor<LambdaUpdateWrapper<Course>> update = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(courseMapper).update(isNull(), update.capture());
        assertAuditOnly(update.getValue(), "course_id", 10L, 2);
    }

    @Test
    void decideCourseNotPublicThrows404() {
        BizException denied = assertThrows(BizException.class, () -> controller.decideCourse(10L, "approve"));
        assertEquals(404, denied.getCode());
        verify(courseMapper, never()).updateById(any(Course.class));
    }

    @Test
    void decideResourceInvalidActionThrows() {
        assertThrows(BizException.class, () -> controller.decideResource(20L, "delete"));
        verify(resourceMapper, never()).update(any(), any());
    }

    @Test
    void resourceAuditCannotOverwriteGenerationOrParseFields() {
        when(resourceMapper.update(isNull(), any())).thenReturn(1);

        controller.decideResource(20L, "approve");

        ArgumentCaptor<LambdaUpdateWrapper<DocResource>> update = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(resourceMapper).update(isNull(), update.capture());
        assertAuditOnly(update.getValue(), "resource_id", 20L, 1);
        assertTrue(update.getValue().getSqlSegment().contains("visibility"));
        verify(resourceMapper, never()).selectById(any());
        verify(resourceMapper, never()).updateById(any(DocResource.class));
    }

    @Test
    void resourceWithdrawnFromPublicApplicationCannotBeApproved() {
        BizException denied = assertThrows(BizException.class, () -> controller.decideResource(20L, "approve"));
        assertEquals(404, denied.getCode());
    }

    @Test
    void decidePostApproveMakesFeedVisible() {
        when(postMapper.update(isNull(), any())).thenReturn(1);

        controller.decidePost(30L, "approve");

        ArgumentCaptor<LambdaUpdateWrapper<Post>> update = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(postMapper).update(isNull(), update.capture());
        assertAuditOnly(update.getValue(), "post_id", 30L, 1);
    }

    @Test
    void decidePostRejectKeepsInvisible() {
        when(postMapper.update(isNull(), any())).thenReturn(1);

        controller.decidePost(30L, "reject");

        ArgumentCaptor<LambdaUpdateWrapper<Post>> update = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(postMapper).update(isNull(), update.capture());
        assertAuditOnly(update.getValue(), "post_id", 30L, 2);
    }

    @Test
    void decidePostMissingThrows404() {
        BizException denied = assertThrows(BizException.class, () -> controller.decidePost(404L, "approve"));
        assertEquals(404, denied.getCode());
    }

    @Test
    void pendingIncludesPostsSection() {
        Post pendingPost = post(30L, 1L, 0);
        pendingPost.setTitle("求助:递归分块怎么理解");
        when(postMapper.selectList(any())).thenReturn(List.of(pendingPost));

        Result<Map<String, Object>> result = controller.pending();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> posts = (List<Map<String, Object>>) result.getData().get("posts");
        assertEquals(1, posts.size());
        assertEquals("求助:递归分块怎么理解", posts.get(0).get("title"));
        assertEquals(0, posts.get(0).get("auditStatus"));
        assertTrue(posts.get(0).containsKey("authorName"));
    }

    private static void assertAuditOnly(LambdaUpdateWrapper<?> update, String idColumn, Long id, int status) {
        assertTrue(update.getSqlSet().startsWith("audit_status="));
        assertEquals(1, update.getSqlSet().split(",").length);
        assertTrue(update.getSqlSegment().contains(idColumn));
        assertTrue(update.getParamNameValuePairs().containsValue(id));
        String parameter = update.getSqlSet().substring(update.getSqlSet().lastIndexOf('.') + 1,
                update.getSqlSet().length() - 1);
        assertEquals(status, update.getParamNameValuePairs().get(parameter));
    }

    private static Post post(Long id, Long userId, int auditStatus) {
        Post post = new Post();
        post.setPostId(id);
        post.setUserId(userId);
        post.setAuditStatus(auditStatus);
        return post;
    }
}
