package com.rag.edu.knowledge.service.rag;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.edu.course.service.CourseAccessService;
import com.rag.edu.knowledge.dto.AssistantDtos.AssistantVO;
import com.rag.edu.knowledge.dto.KbDtos.KbConfig;
import com.rag.edu.knowledge.entity.QaRecord;
import com.rag.edu.knowledge.mapper.DocChunkMapper;
import com.rag.edu.knowledge.mapper.QaRecordMapper;
import com.rag.edu.knowledge.service.KbConfigService;
import com.rag.edu.system.service.QuotaService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ChatHistoryScopeTest {
    @Test
    @SuppressWarnings("unchecked")
    void reusedSessionKeepsFollowupsButNeverImportsOtherCoursesAssistantsOrLegacyHistory() throws Exception {
        ObjectMapper json = new ObjectMapper();
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ListOperations<String, String> lists = mock(ListOperations.class);
        Map<String, List<String>> history = new HashMap<>();
        history.put("rag:chat:hist:1:same", List.of(json.writeValueAsString(
                Map.of("role", "assistant", "content", "旧版未标范围答案"))));
        when(redis.opsForList()).thenReturn(lists);
        when(lists.range(anyString(), anyLong(), anyLong())).thenAnswer(invocation -> {
            List<String> values = history.getOrDefault(invocation.getArgument(0), List.of());
            int start = Math.max(0, values.size() + invocation.<Long>getArgument(1).intValue());
            return new ArrayList<>(values.subList(start, values.size()));
        });
        when(lists.rightPush(anyString(), anyString())).thenAnswer(invocation -> {
            List<String> values = history.computeIfAbsent(invocation.getArgument(0), key -> new ArrayList<>());
            values.add(invocation.getArgument(1));
            return (long) values.size();
        });

        KbConfigService configs = mock(KbConfigService.class);
        when(configs.get()).thenReturn(new KbConfig(5, 0.5, 500, 50, "", false));
        RetrievalService retrieval = mock(RetrievalService.class);
        when(retrieval.retrieve(anyString(), anyList(), eq(1L), any())).thenReturn(List.of(
                Document.builder().text("本次已授权课程的知识正文")
                        .metadata(Map.of("docId", 2L, "docTitle", "讲义")).build()));
        ChatModel model = mock(ChatModel.class);
        List<String> prompts = new ArrayList<>();
        when(model.call(any(Prompt.class))).thenAnswer(invocation -> {
            prompts.add(invocation.getArgument(0, Prompt.class).getContents());
            return response("回答" + prompts.size());
        });
        when(model.stream(any(Prompt.class))).thenAnswer(invocation -> {
            prompts.add(invocation.getArgument(0, Prompt.class).getContents());
            return Flux.just(response("回答" + prompts.size()));
        });
        QaRecordMapper records = mock(QaRecordMapper.class);
        when(records.insert(any(QaRecord.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, QaRecord.class).setRecordId(42L);
            return 1;
        });
        ChatService chat = new ChatService(model, configs, retrieval, redis, records,
                mock(DocChunkMapper.class), json, mock(CourseAccessService.class), mock(QuotaService.class));
        AssistantVO assistant = new AssistantVO(7L, "助手", "", "", "", 0.7,
                "default", 3, 1, 0, List.of(10L));

        chat.ask(1L, "same", "课程A首次问题", List.of(10L), null);
        chat.askStream(1L, "same", "课程A后续问题", List.of(10L), null)
                .collectList().block(Duration.ofSeconds(5));
        chat.askStream(1L, "same", "课程B问题", List.of(20L), null)
                .collectList().block(Duration.ofSeconds(5));
        chat.ask(1L, "same", "助手独立问题", List.of(10L), assistant);
        chat.ask(1L, "same", "回到课程A", List.of(10L), null);

        assertEquals(5, prompts.size());
        assertFalse(prompts.get(0).contains("【对话历史】"));
        assertTrue(prompts.get(1).contains("课程A首次问题"));
        assertTrue(prompts.get(1).contains("回答1"));
        assertFalse(prompts.get(2).contains("【对话历史】"));
        assertFalse(prompts.get(3).contains("【对话历史】"));
        assertTrue(prompts.get(4).contains("课程A后续问题"));
        assertTrue(prompts.get(4).contains("回答2"));
        assertFalse(prompts.get(4).contains("课程B问题"));
        assertFalse(prompts.get(4).contains("助手独立问题"));
        assertTrue(prompts.stream().noneMatch(prompt -> prompt.contains("旧版未标范围答案")));
        verify(records, times(5)).insert(argThat((QaRecord record) -> "same".equals(record.getSessionId())));
        verify(lists, never()).range(eq("rag:chat:hist:1:same"), anyLong(), anyLong());
    }

    private static ChatResponse response(String content) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(content))));
    }
}
