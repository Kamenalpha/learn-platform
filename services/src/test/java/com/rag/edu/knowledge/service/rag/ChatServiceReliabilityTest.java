package com.rag.edu.knowledge.service.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.edu.common.BizException;
import com.rag.edu.course.service.CourseAccessService;
import com.rag.edu.knowledge.dto.AssistantDtos.AssistantVO;
import com.rag.edu.knowledge.dto.KbDtos.KbConfig;
import com.rag.edu.knowledge.entity.QaRecord;
import com.rag.edu.knowledge.mapper.DocChunkMapper;
import com.rag.edu.knowledge.mapper.QaRecordMapper;
import com.rag.edu.knowledge.service.KbConfigService;
import com.rag.edu.system.service.QuotaService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.data.redis.core.StringRedisTemplate;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ChatServiceReliabilityTest {
    private static final String QUESTION = "什么是进程";
    private final ChatModel model = mock(ChatModel.class);
    private final RetrievalService retrieval = mock(RetrievalService.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final QaRecordMapper records = mock(QaRecordMapper.class);
    private final QuotaService quota = mock(QuotaService.class);
    private final ObjectMapper json = new ObjectMapper();
    private final KbConfig config = new KbConfig(5, 0.5, 500, 50, "", false);
    private final ChatService chat;

    ChatServiceReliabilityTest() {
        KbConfigService configs = mock(KbConfigService.class);
        when(configs.get()).thenReturn(config);
        when(redis.opsForList()).thenThrow(new IllegalStateException("Redis unavailable"));
        when(records.insert(any(QaRecord.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, QaRecord.class).setRecordId(42L);
            return 1;
        });
        chat = new ChatService(model, configs, retrieval, redis, records,
                mock(DocChunkMapper.class), json, mock(CourseAccessService.class), quota);
        knowledge(List.of(Document.builder().text("进程是运行中的程序")
                .metadata(Map.of("docId", 2L, "docTitle", "讲义")).build()));
    }

    @Test
    void noEvidenceReturnsRecordedRefusalWithoutCallingOrChargingModel() {
        knowledge(List.of());

        var response = chat.ask(1L, "session", QUESTION, List.of(10L), null);

        assertEquals("知识库中暂无相关内容", response.answer());
        assertEquals(42L, response.recordId());
        assertTrue(response.references().isEmpty());
        verify(model, never()).call(any(Prompt.class));
        verify(quota, never()).record(anyLong(), anyString());
        verify(records).insert(argThat((QaRecord r) -> "[]".equals(r.getReference())));
    }

    @Test
    void noEvidenceStreamPreservesProtocolAndRefusalWithoutModel() throws Exception {
        knowledge(List.of());

        List<JsonNode> events = events(chat.askStream(1L, "session", QUESTION, List.of(10L), null));

        assertEquals(List.of("refs", "delta", "done"), types(events));
        assertEquals("[]", events.get(0).get("data").asText());
        assertEquals("知识库中暂无相关内容", events.get(1).get("data").asText());
        JsonNode done = json.readTree(events.get(2).get("data").asText());
        assertTrue(done.get("refused").asBoolean());
        assertEquals(42L, done.get("recordId").asLong());
        verify(model, never()).stream(any(Prompt.class));
        verify(quota, never()).record(anyLong(), anyString());
    }

    @Test
    void hidingReferencesDoesNotDiscardRetrievedKnowledge() {
        when(model.call(any(Prompt.class))).thenReturn(response("进程是运行中的程序"));
        AssistantVO assistant = new AssistantVO(1L, "助手", "", "", "", 0.7,
                "default", 0, 0, 0, List.of(10L));

        var answer = chat.ask(1L, "session", QUESTION, List.of(10L), assistant);

        assertEquals("进程是运行中的程序", answer.answer());
        assertTrue(answer.references().isEmpty());
        verify(model).call(argThat((Prompt p) -> p.getContents().contains("进程是运行中的程序")));
        verify(quota).record(1L, QuotaService.CHAT);
    }

    @Test
    void blankRetrievedTextCannotBeUsedAsKnowledge() {
        knowledge(List.of(Document.builder().text(" \n\t")
                .metadata(Map.of("docId", 2L, "docTitle", "空白讲义")).build()));

        var answer = chat.ask(1L, "session", QUESTION, List.of(10L), null);

        assertEquals("知识库中暂无相关内容", answer.answer());
        assertTrue(answer.references().isEmpty());
        verify(model, never()).call(any(Prompt.class));
    }

    @Test
    void skippingBlankChunksKeepsCitationNumbersAligned() {
        var context = chat.buildSourceContext(List.of(
                Document.builder().text(" ").metadata(Map.of("docId", 1L, "docTitle", "空白")).build(),
                Document.builder().text("有效资料").metadata(Map.of("docId", 2L, "docTitle", "讲义")).build()));

        assertEquals(1, context.sources().size());
        assertEquals(2L, context.sources().get(0).docId());
        assertEquals("[1] 讲义\n有效资料\n\n", context.context());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" \n\t"})
    void emptyModelResponseCannotBecomeSuccessfulRecord(String text) {
        when(model.call(any(Prompt.class))).thenReturn(text == null
                ? new ChatResponse(List.of()) : response(text));

        assertThrows(BizException.class, () -> chat.ask(1L, "session", QUESTION, List.of(10L), null));

        verifyNoInteractions(records);
        verify(quota, never()).record(anyLong(), anyString());
        verify(redis, times(1)).opsForList(); // 只允许读取历史，不能写入空回答。
    }

    @Test
    void emptyStreamReportsErrorWithoutPersistingOrCharging() throws Exception {
        when(model.stream(any(Prompt.class))).thenReturn(Flux.empty());

        List<JsonNode> events = events(chat.askStream(1L, "session", QUESTION, List.of(10L), null));

        assertEquals(List.of("refs", "error"), types(events));
        verifyNoInteractions(records);
        verify(quota, never()).record(anyLong(), anyString());
        verify(redis, times(1)).opsForList();
    }

    @Test
    void whitespaceStreamReportsErrorWithoutSuccessfulCompletion() throws Exception {
        when(model.stream(any(Prompt.class))).thenReturn(Flux.just(response(" "), response("\n")));

        List<JsonNode> events = events(chat.askStream(1L, "session", QUESTION, List.of(10L), null));

        assertEquals("error", events.get(events.size() - 1).get("type").asText());
        assertFalse(types(events).contains("done"));
        verifyNoInteractions(records);
        verify(quota, never()).record(anyLong(), anyString());
    }

    @Test
    void interruptedStreamDoesNotSavePartialAnswerOrLeakProviderError() throws Exception {
        when(model.stream(any(Prompt.class))).thenReturn(Flux.concat(
                Flux.just(response("部分回答")),
                Flux.error(new IllegalStateException("private-provider-detail"))));

        List<JsonNode> events = events(chat.askStream(1L, "session", QUESTION, List.of(10L), null));

        assertEquals(List.of("refs", "delta", "error"), types(events));
        assertFalse(events.toString().contains("private-provider-detail"));
        verifyNoInteractions(records);
        verify(quota, never()).record(anyLong(), anyString());
        verify(redis, times(1)).opsForList();
    }

    @Test
    void cancelledStreamDoesNotPersistPartialAnswer() throws Exception {
        when(model.stream(any(Prompt.class))).thenReturn(Flux.just(response("第一段"), response("第二段")));

        List<JsonNode> events = events(chat.askStream(1L, "session", QUESTION, List.of(10L), null).take(2));

        assertEquals(List.of("refs", "delta"), types(events));
        verifyNoInteractions(records);
        verify(quota, never()).record(anyLong(), anyString());
        verify(redis, times(1)).opsForList();
    }

    @Test
    void failedDatabaseWriteDoesNotPolluteConversationHistory() {
        when(model.call(any(Prompt.class))).thenReturn(response("进程是运行中的程序"));
        when(records.insert(any(QaRecord.class))).thenThrow(new IllegalStateException("database unavailable"));

        assertThrows(IllegalStateException.class,
                () -> chat.ask(1L, "session", QUESTION, List.of(10L), null));

        verify(redis, times(1)).opsForList();
        verify(quota, never()).record(anyLong(), anyString());
    }

    @Test
    void failedStreamDatabaseWriteDoesNotSendDoneOrPolluteHistory() throws Exception {
        when(model.stream(any(Prompt.class))).thenReturn(Flux.just(response("进程是运行中的程序")));
        when(records.insert(any(QaRecord.class))).thenThrow(new IllegalStateException("database unavailable"));

        List<JsonNode> events = events(chat.askStream(1L, "session", QUESTION, List.of(10L), null));

        assertEquals(List.of("refs", "delta", "error"), types(events));
        verify(redis, times(1)).opsForList();
        verify(quota, never()).record(anyLong(), anyString());
    }

    @Test
    void eachStreamSubscriptionHasItsOwnAnswerBuffer() throws Exception {
        when(model.stream(any(Prompt.class))).thenReturn(Flux.just(response("回答 [1]")));
        Flux<String> stream = chat.askStream(1L, "session", QUESTION, List.of(10L), null);

        assertEquals(List.of("refs", "delta", "done"), types(events(stream)));
        assertEquals(List.of("refs", "delta", "done"), types(events(stream)));

        verify(records, times(2)).insert(argThat((QaRecord r) -> "回答 [1]".equals(r.getAnswer())));
    }

    @Test
    void modelRefusalClearsReferencesButStillRecordsActualModelUsage() throws Exception {
        when(model.stream(any(Prompt.class))).thenReturn(Flux.just(response("**知识库中暂无相关内容**")));

        List<JsonNode> events = events(chat.askStream(1L, "session", QUESTION, List.of(10L), null));

        JsonNode done = json.readTree(events.get(events.size() - 1).get("data").asText());
        assertTrue(done.get("refused").asBoolean());
        verify(records).insert(argThat((QaRecord r) -> "[]".equals(r.getReference())));
        verify(quota).record(1L, QuotaService.CHAT);
    }

    private void knowledge(List<Document> documents) {
        when(retrieval.retrieve(QUESTION, List.of(10L), 1L, config)).thenReturn(documents);
    }

    private static ChatResponse response(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    private List<JsonNode> events(Flux<String> stream) throws Exception {
        List<JsonNode> result = new java.util.ArrayList<>();
        for (String frame : stream.collectList().block(Duration.ofSeconds(5))) {
            result.add(json.readTree(frame));
        }
        return result;
    }

    private static List<String> types(List<JsonNode> events) {
        return events.stream().map(event -> event.get("type").asText()).toList();
    }
}
