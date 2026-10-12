package com.rag.edu.community.service;

import com.rag.edu.common.BizException;
import com.rag.edu.common.LoginUser;
import com.rag.edu.common.UserContext;
import com.rag.edu.community.entity.Post;
import com.rag.edu.community.entity.Answer;
import com.rag.edu.community.entity.Comment;
import com.rag.edu.community.mapper.AnswerMapper;
import com.rag.edu.community.mapper.CommentMapper;
import com.rag.edu.community.mapper.PostLikeMapper;
import com.rag.edu.community.mapper.PostMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 社区帖审核流测试:新帖进入待审(0),feed 携带当前用户(本人视角可见自己的待审帖).
 */
class CommunityServiceTest {

    private final PostMapper postMapper = mock(PostMapper.class);
    private final AnswerMapper answerMapper = mock(AnswerMapper.class);
    private final CommentMapper commentMapper = mock(CommentMapper.class);
    private final PostLikeMapper likeMapper = mock(PostLikeMapper.class);
    private final CommunityService service = new CommunityService(
            postMapper, answerMapper, commentMapper, likeMapper);

    @AfterEach
    void clearUserContext() {
        UserContext.clear();
    }

    @Test
    void createPostEntersPendingAudit() {
        Post post = new Post();
        post.setTitle("测试帖");
        post.setContent("内容");

        Post created = service.createPost(1L, post);

        assertEquals(0, created.getAuditStatus());
        assertEquals(1L, created.getUserId());
        verify(postMapper).insert(created);
    }

    @Test
    void feedPassesCurrentUserId() {
        UserContext.set(new LoginUser(1L, "student", 0));

        service.feed(null, null);

        verify(postMapper).listFeed(any(), any(), eq(1L));
    }

    @Test
    void feedWithoutLoginPassesNullUser() {
        UserContext.clear();

        service.feed(null, null);

        verify(postMapper).listFeed(any(), any(), eq((Long) null));
    }

    @Test
    void pendingAndRejectedPostsDenyOtherUsersBeforeAnyReadOrWrite() {
        UserContext.set(new LoginUser(1L, "other-user", 0));
        Post post = post(0);
        when(postMapper.selectById(30L)).thenReturn(post);
        for (int status : new int[]{0, 2}) {
            post.setAuditStatus(status);
            assertEquals(404, assertThrows(BizException.class, () -> service.detail(30L)).getCode());
            assertThrows(BizException.class, () -> service.addAnswer(30L, 1L, "回答"));
            assertThrows(BizException.class, () -> service.addComment(30L, null, 1L, "评论"));
            assertThrows(BizException.class, () -> service.toggleLike(30L, 1L));
        }
        verify(postMapper, never()).addView(30L);
        verify(postMapper, never()).updateById(any(Post.class));
        verifyNoInteractions(answerMapper, commentMapper, likeMapper);
    }

    @Test
    void approvedPostsAndOwnerOrAdminViewsRemainReadable() {
        Post post = post(1);
        when(postMapper.selectById(30L)).thenReturn(post);
        when(answerMapper.listByPost(30L)).thenReturn(List.of());
        when(commentMapper.listByPost(30L)).thenReturn(List.of());
        UserContext.set(new LoginUser(1L, "other-user", 0));
        assertSame(post, service.detail(30L).get("post"));
        post.setAuditStatus(0);
        UserContext.set(new LoginUser(2L, "owner", 0));
        assertSame(post, service.detail(30L).get("post"));
        post.setAuditStatus(2);
        UserContext.set(new LoginUser(3L, "admin", 1));
        assertSame(post, service.detail(30L).get("post"));
    }

    @Test
    void commentCannotReferToAnAnswerInAnotherPost() {
        when(postMapper.selectById(30L)).thenReturn(post(1));
        Answer answer = new Answer();
        answer.setAnswerId(40L);
        answer.setPostId(99L);
        when(answerMapper.selectById(40L)).thenReturn(answer);

        assertThrows(BizException.class, () -> service.addComment(30L, 40L, 1L, "评论"));
        verify(commentMapper, never()).insert(any(Comment.class));
        verify(postMapper, never()).updateById(any(Post.class));
    }

    private static Post post(int status) {
        Post post = new Post();
        post.setPostId(30L);
        post.setUserId(2L);
        post.setAuditStatus(status);
        return post;
    }
}
