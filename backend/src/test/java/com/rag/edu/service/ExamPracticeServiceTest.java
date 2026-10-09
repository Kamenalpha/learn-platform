package com.rag.edu.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rag.edu.common.BizException;
import com.rag.edu.dto.QuestionDtos.GeneratedQuestion;
import com.rag.edu.dto.QuestionDtos.GradeItem;
import com.rag.edu.dto.QuestionDtos.GradeReq;
import com.rag.edu.entity.ExamAnswer;
import com.rag.edu.entity.ExamRecord;
import com.rag.edu.entity.KnowledgePoint;
import com.rag.edu.entity.Mistake;
import com.rag.edu.entity.Paper;
import com.rag.edu.entity.PaperQuestion;
import com.rag.edu.entity.Question;
import com.rag.edu.mapper.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ExamPracticeServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final QuestionMapper questionMapper = mock(QuestionMapper.class);
    private final PaperMapper paperMapper = mock(PaperMapper.class);
    private final PaperQuestionMapper paperQuestionMapper = mock(PaperQuestionMapper.class);
    private final ExamRecordMapper examRecordMapper = mock(ExamRecordMapper.class);
    private final ExamAnswerMapper examAnswerMapper = mock(ExamAnswerMapper.class);
    private final MistakeMapper mistakeMapper = mock(MistakeMapper.class);
    private final KnowledgePointMapper knowledgePointMapper = mock(KnowledgePointMapper.class);
    private final AiDiagnosisMapper aiDiagnosisMapper = mock(AiDiagnosisMapper.class);
    private final ChatModel chatModel = mock(ChatModel.class);
    /** 判分回流已收口到复习调度:错题本写入/推进不再由本服务直接完成,断言改为验证委派。 */
    private final ReviewService reviewService = mock(ReviewService.class);
    private final ExamPracticeService service = new ExamPracticeService(chatModel,
            mock(ExamSourceMapper.class), questionMapper, paperMapper, paperQuestionMapper,
            examRecordMapper, examAnswerMapper, mistakeMapper,
            knowledgePointMapper, aiDiagnosisMapper, mock(StudyLogService.class),
            mock(CourseAccessService.class), mock(QuotaService.class), reviewService);

    @Test
    void optionsAreStoredAsJsonArrayAndNullForNonChoice() {
        assertEquals("[\"A.甲\",\"B.乙\"]", service.serializeOptions(List.of("A.甲", "B.乙")));
        assertNull(service.serializeOptions(null));
        assertNull(service.serializeOptions(List.of()));
    }

    @Test
    void paperDetailDoesNotExposeAnswersBeforeSubmission() throws Exception {
        Paper paper = paper(2L, 1L, 30);
        PaperQuestion relation = new PaperQuestion();
        relation.setPaperId(2L);
        relation.setQuestionId(3L);
        Question question = new Question();
        question.setQuestionId(3L);
        question.setQtype(0);
        question.setStem("题干");
        question.setOptions("[\"A.甲\",\"B.乙\"]");
        question.setAnswer("A");
        question.setAnalysis("保密解析");
        when(paperMapper.selectById(2L)).thenReturn(paper);
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(relation));
        when(questionMapper.selectById(3L)).thenReturn(question);

        String json = objectMapper.writeValueAsString(service.paperDetail(2L, 1L));

        assertFalse(json.contains("保密解析"));
        assertFalse(json.contains("\"answer\""));
        assertTrue(json.contains("\"options\":[\"A.甲\",\"B.乙\"]"));
    }

    @Test
    void submittedExamCannotBeSubmittedAgain() {
        ExamRecord exam = exam(5L, 1L, 1, LocalDateTime.now());
        when(examRecordMapper.selectById(5L)).thenReturn(exam);

        BizException error = assertThrows(BizException.class,
                () -> service.grade(1L, new GradeReq(5L, List.of())));

        assertEquals("考试已交卷,请勿重复提交", error.getMessage());
    }

    @Test
    void expiredExamIsClosedWithoutGrading() {
        ExamRecord exam = exam(5L, 1L, 0, LocalDateTime.now().minusMinutes(31));
        when(examRecordMapper.selectById(5L)).thenReturn(exam);
        when(paperMapper.selectById(2L)).thenReturn(paper(2L, 1L, 30));
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of());
        when(examRecordMapper.claim(any(), any(), any(Integer.class), any())).thenReturn(1);

        Map<String, Object> result = service.grade(1L, new GradeReq(5L, List.of()));

        assertEquals("expired", result.get("status"));
        assertEquals("考试已截止", result.get("message"));
    }

    @Test
    void variantsPaperIsBuiltAsLightweightPractice() {
        Mistake mistake = new Mistake();
        mistake.setMistakeId(7L);
        mistake.setUserId(1L);
        mistake.setQuestionId(3L);
        Question origin = new Question();
        origin.setQuestionId(3L);
        origin.setOwnerId(1L);
        origin.setKpId(5L);
        origin.setQtype(0);
        origin.setStem("求 f(x)=x² 的导数");
        origin.setOptions("[\"A.2x\",\"B.x\"]");
        origin.setAnswer("A");
        origin.setAnalysis("求导公式");
        origin.setDifficulty(2);
        KnowledgePoint kp = new KnowledgePoint();
        kp.setKpId(5L);
        kp.setKpName("导数");
        when(mistakeMapper.selectById(7L)).thenReturn(mistake);
        when(questionMapper.selectById(3L)).thenReturn(origin);
        when(knowledgePointMapper.selectById(5L)).thenReturn(kp);
        when(examRecordMapper.selectList(any())).thenReturn(List.of());
        AtomicLong ids = new AtomicLong(100);
        when(questionMapper.insert(any(Question.class))).thenAnswer(inv -> {
            inv.getArgument(0, Question.class).setQuestionId(ids.getAndIncrement());
            return 1;
        });
        when(paperMapper.insert(any(Paper.class))).thenAnswer(inv -> {
            inv.getArgument(0, Paper.class).setPaperId(9L);
            return 1;
        });

        ExamPracticeService spy = spy(service);
        GeneratedQuestion variant = new GeneratedQuestion(0, "求 g(t)=3t² 的导数", List.of("A.6t", "B.3t"), "A",
                "同考点变式解析", null);
        doReturn(List.of(variant, variant)).when(spy).requestVariants(anyString());

        Map<String, Object> result = spy.generateVariants(1L, 7L);

        assertEquals(9L, result.get("paperId"));
        ArgumentCaptor<Paper> paperCaptor = ArgumentCaptor.forClass(Paper.class);
        verify(paperMapper).insert(paperCaptor.capture());
        Paper savedPaper = paperCaptor.getValue();
        assertEquals(ExamPracticeService.SOURCE_VARIANT, savedPaper.getSourceType());
        assertEquals(0, savedPaper.getDurationMin());
        assertTrue(savedPaper.getTitle().startsWith("变式训练"));
        assertTrue(savedPaper.getTitle().contains("导数"));
        ArgumentCaptor<Question> questionCaptor = ArgumentCaptor.forClass(Question.class);
        verify(questionMapper, times(2)).insert(questionCaptor.capture());
        Question savedQuestion = questionCaptor.getValue();
        assertEquals(ExamPracticeService.SOURCE_VARIANT, savedQuestion.getSourceType());
        assertEquals(5L, savedQuestion.getKpId());
        verify(paperQuestionMapper, times(2)).insert(any(PaperQuestion.class));
        assertEquals(20, savedPaper.getTotalScore());
    }

    @Test
    void variantsRejectOtherUsersMistake() {
        Mistake mistake = new Mistake();
        mistake.setMistakeId(7L);
        mistake.setUserId(2L);
        mistake.setQuestionId(3L);
        when(mistakeMapper.selectById(7L)).thenReturn(mistake);

        BizException error = assertThrows(BizException.class, () -> service.generateVariants(1L, 7L));

        assertEquals(404, error.getCode());
        assertEquals("错题不存在", error.getMessage());
    }

    @Test
    void variantsWrapLlmFailureAsBizException() {
        Mistake mistake = new Mistake();
        mistake.setMistakeId(7L);
        mistake.setUserId(1L);
        mistake.setQuestionId(3L);
        Question origin = new Question();
        origin.setQuestionId(3L);
        origin.setQtype(0);
        origin.setStem("题干");
        when(mistakeMapper.selectById(7L)).thenReturn(mistake);
        when(questionMapper.selectById(3L)).thenReturn(origin);
        when(examRecordMapper.selectList(any())).thenReturn(List.of());
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("boom"));

        BizException error = assertThrows(BizException.class, () -> service.generateVariants(1L, 7L));

        assertTrue(error.getMessage().startsWith("大模型出题失败"));
    }

    @Test
    void aiCommentIsPersistedAsDiagnosisButFailurePlaceholderIsSkipped() {
        Question q = new Question();
        q.setQuestionId(3L);
        q.setKpId(5L);
        ExamAnswer good = new ExamAnswer();
        good.setExamAnswerId(11L);
        good.setAiComment("对二阶求导链式法则理解不足,建议复习复合函数求导。");
        ExamAnswer failed = new ExamAnswer();
        failed.setExamAnswerId(12L);
        failed.setAiComment("AI评分失败,待人工复核");

        service.recordAiDiagnosis(1L, q, good);
        service.recordAiDiagnosis(1L, q, failed);
        service.recordAiDiagnosis(1L, q, new ExamAnswer());

        ArgumentCaptor<com.rag.edu.entity.AiDiagnosis> captor =
                ArgumentCaptor.forClass(com.rag.edu.entity.AiDiagnosis.class);
        verify(aiDiagnosisMapper, times(1)).insert(captor.capture());
        assertEquals(5L, captor.getValue().getKpId());
        assertEquals(11L, captor.getValue().getRefId());
        assertTrue(captor.getValue().getContent().contains("链式法则"));
    }

    // ---- 回归:cb45aa2「逐题明细透出」不改变判分语义 ----

    @Test
    void gradeExposesFullPerQuestionDetailAndKeepsScoringSemantics() {
        ExamRecord exam = exam(5L, 1L, 0, LocalDateTime.now());
        when(examRecordMapper.selectById(5L)).thenReturn(exam);
        when(paperMapper.selectById(2L)).thenReturn(paper(2L, 1L, 30));
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(
                paperQuestion(101L, 10, 0), paperQuestion(102L, 10, 1)));
        when(examRecordMapper.claim(any(), any(), any(Integer.class), any())).thenReturn(1);
        when(questionMapper.selectById(101L))
                .thenReturn(question(101L, 0, "客观题干", "[\"A.甲\",\"B.乙\"]", "A", "客观解析"));
        when(questionMapper.selectById(102L))
                .thenReturn(question(102L, 4, "主观题干", null, "参考答案", "主观解析"));
        // 主观题无 sub>=60 的 AI 返回 -> 走降级占位分支
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("ai down"));

        Map<String, Object> result = service.grade(1L, new GradeReq(5L, List.of(
                new GradeItem(101L, "A"), new GradeItem(102L, "我的作答"))));

        assertEquals("submitted", result.get("status"));
        assertEquals(10.0, (double) result.get("score"), 1e-9);   // 客观满分10 + 主观0
        assertEquals(20.0, (double) result.get("total"), 1e-9);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) result.get("items");
        assertEquals(2, items.size());

        Map<String, Object> objective = items.get(0);
        assertEquals(1, objective.get("order"));            // 1 基且随试卷顺序递增
        assertEquals(101L, objective.get("questionId"));
        assertEquals(0, objective.get("qtype"));
        assertEquals("客观题干", objective.get("stem"));
        assertEquals(List.of("A.甲", "B.乙"), objective.get("options"));
        assertEquals("A", objective.get("userAnswer"));
        assertEquals("A", objective.get("correctAnswer"));
        assertEquals("客观解析", objective.get("analysis"));
        assertEquals(Boolean.TRUE, objective.get("correct"));
        assertEquals(10, objective.get("score"));           // 客观全对=满分(10)
        assertFalse(objective.containsKey("aiComment"));    // 客观题不透出 AI 字段
        assertFalse(objective.containsKey("aiScore"));
        assertNotEquals(Boolean.TRUE, objective.get("aiFailed")); // 客观题不标记「待复核」

        Map<String, Object> subjective = items.get(1);
        assertEquals(2, subjective.get("order"));
        assertEquals(4, subjective.get("qtype"));
        assertEquals(List.of(), subjective.get("options")); // 非选择题选项为空数组,非 null
        assertEquals("我的作答", subjective.get("userAnswer"));
        assertEquals("参考答案", subjective.get("correctAnswer"));
        assertEquals("主观解析", subjective.get("analysis"));
        assertEquals(Boolean.FALSE, subjective.get("correct"));
        assertEquals(0.0, (double) subjective.get("score"), 1e-9);
        assertEquals("AI评分失败,待人工复核", subjective.get("aiComment")); // 失败仍透出
        assertEquals(0.0, (double) subjective.get("aiScore"), 1e-9);
        assertEquals(Boolean.TRUE, subjective.get("aiFailed")); // AI 判分失败 → 前端显示「待复核」而非「错」

        // 作答落库与判分副作用:客观对 -> isCorrect=1;主观 AI 评分失败 -> 不入错题本、不写 AI 诊断
        ArgumentCaptor<ExamAnswer> eaCaptor = ArgumentCaptor.forClass(ExamAnswer.class);
        verify(examAnswerMapper, times(2)).insert(eaCaptor.capture());
        assertEquals(1, eaCaptor.getAllValues().get(0).getIsCorrect());
        assertNull(eaCaptor.getAllValues().get(0).getAiComment());
        assertEquals("AI评分失败,待人工复核", eaCaptor.getAllValues().get(1).getAiComment());
        // 判分回流:客观题答对走推进(不写错题本),主观题 AI 失败则完全不回流
        verify(reviewService).onGraded(eq(1L), eq(101L), eq(true), any());
        verify(reviewService, never()).onGraded(any(), eq(102L), anyBoolean(), any());
        verify(aiDiagnosisMapper, never()).insert(any(com.rag.edu.entity.AiDiagnosis.class));
    }

    @Test
    void gradeExposesAiCommentAndScoreOnSuccessfulSubjectiveGrade() {
        ExamRecord exam = exam(5L, 1L, 0, LocalDateTime.now());
        when(examRecordMapper.selectById(5L)).thenReturn(exam);
        when(paperMapper.selectById(2L)).thenReturn(paper(2L, 1L, 30));
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(paperQuestion(401L, 10, 0)));
        when(examRecordMapper.claim(any(), any(), any(Integer.class), any())).thenReturn(1);
        when(questionMapper.selectById(401L))
                .thenReturn(question(401L, 4, "简答题干", null, "参考答案", "解析"));
        when(chatModel.call(any(Prompt.class))).thenReturn(reflectiveChatResponse(
                "{\"score\":80.0,\"comment\":\"结构清晰,论证充分\"}"));

        Map<String, Object> result = service.grade(1L,
                new GradeReq(5L, List.of(new GradeItem(401L, "我的作答"))));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) result.get("items");
        assertEquals(1, items.size());
        Map<String, Object> item = items.get(0);
        assertEquals(4, item.get("qtype"));
        assertEquals(Boolean.TRUE, item.get("correct"));            // 80>=60
        assertEquals(8.0, (double) item.get("score"), 1e-9);       // 按 AI 百分比折算 10*80/100
        assertEquals("结构清晰,论证充分", item.get("aiComment"));
        assertEquals(80.0, (double) item.get("aiScore"), 1e-9);
        assertEquals(8.0, (double) result.get("score"), 1e-9);
        verify(reviewService).onGraded(eq(1L), eq(401L), eq(true), any());  // 及格 → 推进而非入错题本
        verify(aiDiagnosisMapper, times(1)).insert(any(com.rag.edu.entity.AiDiagnosis.class));
    }

    @Test
    void gradeToleratesNullAnswerAndAnalysisAndUnansweredQuestion() throws Exception {
        ExamRecord exam = exam(5L, 1L, 0, LocalDateTime.now());
        when(examRecordMapper.selectById(5L)).thenReturn(exam);
        when(paperMapper.selectById(2L)).thenReturn(paper(2L, 1L, 30));
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(
                paperQuestion(201L, 10, 0), paperQuestion(202L, 10, 1)));
        when(examRecordMapper.claim(any(), any(), any(Integer.class), any())).thenReturn(1);
        when(questionMapper.selectById(201L))                       // answer/analysis 均为 null
                .thenReturn(question(201L, 0, "题干A", null, null, null));
        when(questionMapper.selectById(202L))
                .thenReturn(question(202L, 0, "题干B", null, "对", "解析B"));

        // 202 未作答(GradeReq 里缺该 questionId)
        Map<String, Object> result = service.grade(1L,
                new GradeReq(5L, List.of(new GradeItem(201L, "B"))));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) result.get("items");
        assertEquals(2, items.size());
        Map<String, Object> a = items.get(0);
        assertNull(a.get("correctAnswer"));
        assertNull(a.get("analysis"));
        assertEquals(Boolean.FALSE, a.get("correct"));               // null 答案 vs "B" 判错,不 NPE
        Map<String, Object> b = items.get(1);
        assertEquals("", b.get("userAnswer"));                       // 未作答 -> 空串而非 null
        assertEquals(Boolean.FALSE, b.get("correct"));

        String json = objectMapper.writeValueAsString(items);        // 含 null 仍可序列化
        assertTrue(json.contains("\"userAnswer\":\"\""));
        assertTrue(json.contains("\"analysis\":null"));
    }

    @Test
    void gradeRoutesNullQtypeQuestionToAiGradingWithoutNpe() {
        ExamRecord exam = exam(5L, 1L, 0, LocalDateTime.now());
        when(examRecordMapper.selectById(5L)).thenReturn(exam);
        when(paperMapper.selectById(2L)).thenReturn(paper(2L, 1L, 30));
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(paperQuestion(301L, 10, 0)));
        when(examRecordMapper.claim(any(), any(), any(Integer.class), any())).thenReturn(1);
        when(questionMapper.selectById(301L))
                .thenReturn(question(301L, null, "qtype为空的题", null, "答案", "解析"));
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("ai down"));

        Map<String, Object> result = service.grade(1L,
                new GradeReq(5L, List.of(new GradeItem(301L, "任意作答"))));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) result.get("items");
        assertNull(items.get(0).get("qtype"));
        assertTrue(items.get(0).containsKey("aiComment")); // 走主观题分支(含 AI 字段)
        assertEquals("AI评分失败,待人工复核", items.get(0).get("aiComment"));
    }

    @Test
    void gradeRejectsAnswerBelongingToAnotherPaper() {
        ExamRecord exam = exam(5L, 1L, 0, LocalDateTime.now());
        when(examRecordMapper.selectById(5L)).thenReturn(exam);
        when(paperMapper.selectById(2L)).thenReturn(paper(2L, 1L, 30));
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(paperQuestion(501L, 10, 0)));

        BizException error = assertThrows(BizException.class, () -> service.grade(1L,
                new GradeReq(5L, List.of(new GradeItem(999L, "x")))));

        assertEquals("提交内容包含不属于该试卷的题目", error.getMessage());
    }

    @Test
    void expiredExamResultStillOmitsItemDetails() {
        ExamRecord exam = exam(5L, 1L, 0, LocalDateTime.now().minusMinutes(31));
        when(examRecordMapper.selectById(5L)).thenReturn(exam);
        when(paperMapper.selectById(2L)).thenReturn(paper(2L, 1L, 30));
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of());
        when(examRecordMapper.claim(any(), any(), any(Integer.class), any())).thenReturn(1);

        Map<String, Object> result = service.grade(1L, new GradeReq(5L, List.of()));

        assertEquals("expired", result.get("status"));
        assertFalse(result.containsKey("items"));
    }

    // ---- 回归:AI 评分失败 ≠ 学生答错(错题本守卫) ----

    @Test
    void aiGradeFailureDoesNotPolluteMistakeBook() {
        ExamRecord exam = exam(5L, 1L, 0, LocalDateTime.now());
        when(examRecordMapper.selectById(5L)).thenReturn(exam);
        when(paperMapper.selectById(2L)).thenReturn(paper(2L, 1L, 30));
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(paperQuestion(601L, 10, 0)));
        when(examRecordMapper.claim(any(), any(), any(Integer.class), any())).thenReturn(1);
        when(questionMapper.selectById(601L))
                .thenReturn(question(601L, 4, "简答", null, "参考答案", "解析"));
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("llm down"));

        service.grade(1L, new GradeReq(5L, List.of(new GradeItem(601L, "作答"))));

        // 失败降级(score=0、comment="AI评分失败,待人工复核")是"无结论",不得回流复习调度
        verify(reviewService, never()).onGraded(any(), any(), anyBoolean(), any());
        // 但作答仍照常落库
        verify(examAnswerMapper, times(1)).insert(any(ExamAnswer.class));
    }

    @Test
    void realLowAiScoreStillRecordsMistake() {
        ExamRecord exam = exam(5L, 1L, 0, LocalDateTime.now());
        when(examRecordMapper.selectById(5L)).thenReturn(exam);
        when(paperMapper.selectById(2L)).thenReturn(paper(2L, 1L, 30));
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(paperQuestion(602L, 10, 0)));
        when(examRecordMapper.claim(any(), any(), any(Integer.class), any())).thenReturn(1);
        when(questionMapper.selectById(602L))
                .thenReturn(question(602L, 4, "简答", null, "参考答案", "解析"));
        when(chatModel.call(any(Prompt.class))).thenReturn(reflectiveChatResponse(
                "{\"score\":30.0,\"comment\":\"要点缺失,建议补充\"}"));

        service.grade(1L, new GradeReq(5L, List.of(new GradeItem(602L, "作答"))));

        // AI 正常判低分(30 < 60)属真实答错,仍回流复习调度(防守卫被写成"主观题一律不回流")
        verify(reviewService).onGraded(eq(1L), eq(602L), eq(false), any());
        verify(aiDiagnosisMapper, times(1)).insert(any(com.rag.edu.entity.AiDiagnosis.class));
    }

    @Test
    void wrongObjectiveAnswerStillRecordsMistake() {
        ExamRecord exam = exam(5L, 1L, 0, LocalDateTime.now());
        when(examRecordMapper.selectById(5L)).thenReturn(exam);
        when(paperMapper.selectById(2L)).thenReturn(paper(2L, 1L, 30));
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(paperQuestion(603L, 10, 0)));
        when(examRecordMapper.claim(any(), any(), any(Integer.class), any())).thenReturn(1);
        when(questionMapper.selectById(603L))
                .thenReturn(question(603L, 0, "单选", "[\"A.甲\",\"B.乙\"]", "A", "解析"));

        service.grade(1L, new GradeReq(5L, List.of(new GradeItem(603L, "B"))));

        // 客观题答错仍照常回流(守卫不得误伤客观题路径)
        verify(reviewService).onGraded(eq(1L), eq(603L), eq(false), any());
    }

    /** 构造一个返回固定文本内容的 ChatResponse,供主观题 AI 评分路径使用 */
    private static ChatResponse reflectiveChatResponse(String content) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(content))));
    }

    private static PaperQuestion paperQuestion(Long questionId, int score, int orderNum) {
        PaperQuestion pq = new PaperQuestion();
        pq.setPaperId(2L);
        pq.setQuestionId(questionId);
        pq.setScore(score);
        pq.setOrderNum(orderNum);
        return pq;
    }

    private static Question question(Long questionId, Integer qtype, String stem,
                                     String options, String answer, String analysis) {
        Question q = new Question();
        q.setQuestionId(questionId);
        q.setQtype(qtype);
        q.setStem(stem);
        q.setOptions(options);
        q.setAnswer(answer);
        q.setAnalysis(analysis);
        return q;
    }

    private static Paper paper(Long paperId, Long userId, int durationMin) {
        Paper paper = new Paper();
        paper.setPaperId(paperId);
        paper.setUserId(userId);
        paper.setDurationMin(durationMin);
        return paper;
    }

    private static ExamRecord exam(Long examId, Long userId, int status, LocalDateTime startTime) {
        ExamRecord exam = new ExamRecord();
        exam.setExamId(examId);
        exam.setUserId(userId);
        exam.setPaperId(2L);
        exam.setStatus(status);
        exam.setStartTime(startTime);
        return exam;
    }
}
