package com.rag.edu.exam.service;

import com.rag.edu.course.mapper.KnowledgePointMapper;
import com.rag.edu.course.service.CourseAccessService;
import com.rag.edu.exam.mapper.ExamAnswerMapper;
import com.rag.edu.exam.mapper.ExamRecordMapper;
import com.rag.edu.exam.mapper.ExamSourceMapper;
import com.rag.edu.exam.mapper.MistakeMapper;
import com.rag.edu.exam.mapper.PaperMapper;
import com.rag.edu.exam.mapper.PaperQuestionMapper;
import com.rag.edu.exam.mapper.QuestionMapper;
import com.rag.edu.learning.mapper.AiDiagnosisMapper;
import com.rag.edu.learning.service.ReviewService;
import com.rag.edu.learning.service.StudyLogService;
import com.rag.edu.system.service.QuotaService;

import com.rag.edu.exam.dto.QuestionDtos.GradeItem;
import com.rag.edu.exam.dto.QuestionDtos.GradeReq;
import com.rag.edu.learning.entity.AiDiagnosis;
import com.rag.edu.exam.entity.ExamRecord;
import com.rag.edu.exam.entity.Paper;
import com.rag.edu.exam.entity.PaperQuestion;
import com.rag.edu.exam.entity.Question;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Phase1 判分降级语义的**极端场景**回归(T1-1 / 9421b3b / 9e107bd 的交叉验证)。
 *
 * <p>由 QA 新增:证明「整卷主观题 AI 全部失败」时结果页数据自洽——每题 aiFailed=true、
 * 逐题得分 0、总分 0 且 total 不缩水,前端可据此显示「待复核」与「总分可能偏低」;
 * 同时证明 AI 正常判低分仍照常入错题本(守卫没有过度抑制)。</p>
 */
class ExamPracticeDegradeRegressionTest {

    private static final String FAIL_COMMENT = "AI评分失败,可重试评分";

    private final QuestionMapper questionMapper = mock(QuestionMapper.class);
    private final PaperMapper paperMapper = mock(PaperMapper.class);
    private final PaperQuestionMapper paperQuestionMapper = mock(PaperQuestionMapper.class);
    private final ExamRecordMapper examRecordMapper = mock(ExamRecordMapper.class);
    private final ExamAnswerMapper examAnswerMapper = mock(ExamAnswerMapper.class);
    private final MistakeMapper mistakeMapper = mock(MistakeMapper.class);
    private final KnowledgePointMapper knowledgePointMapper = mock(KnowledgePointMapper.class);
    private final AiDiagnosisMapper aiDiagnosisMapper = mock(AiDiagnosisMapper.class);
    private final ChatModel chatModel = mock(ChatModel.class);
    /** 判分回流已收口到复习调度,错题本的写入不再由本服务直接完成,故断言改为验证委派。 */
    private final ReviewService reviewService = mock(ReviewService.class);
    private final ExamPracticeService service = new ExamPracticeService(chatModel,
            mock(ExamSourceMapper.class), questionMapper, paperMapper, paperQuestionMapper,
            examRecordMapper, examAnswerMapper, mistakeMapper,
            knowledgePointMapper, aiDiagnosisMapper, mock(StudyLogService.class),
            mock(CourseAccessService.class), mock(QuotaService.class), reviewService,
            new TransactionTemplate(mock(PlatformTransactionManager.class)));

    @BeforeEach
    void gradingClaimsAndFinalWritesSucceed() {
        when(examRecordMapper.claim(any(), any(), anyInt(), any())).thenReturn(1);
        when(examRecordMapper.beginGrading(any(), any(), any(), anyString(), any())).thenReturn(1);
        when(examRecordMapper.finishGrading(any(), any(), anyString(), anyDouble())).thenReturn(1);
        when(examRecordMapper.renewGrading(any(), any(), anyString(), any())).thenReturn(1);
    }

    @Test
    void allSubjectiveQuestionsAiFailureYieldsZeroScoreAndAllPendingReview() {
        // 3 道主观题,每题 10 分 → total=30;AI 全部失败 → 得分 0
        when(examRecordMapper.selectById(5L)).thenReturn(exam(5L, 1L, 0, LocalDateTime.now()));
        when(paperMapper.selectById(2L)).thenReturn(paper(2L, 1L, 30));
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(
                paperQuestion(301L, 10, 0), paperQuestion(302L, 10, 1), paperQuestion(303L, 10, 2)));
        when(examRecordMapper.claim(any(), any(), any(Integer.class), any())).thenReturn(1);
        when(questionMapper.selectById(301L)).thenReturn(subjective(301L, "S1"));
        when(questionMapper.selectById(302L)).thenReturn(subjective(302L, "S2"));
        when(questionMapper.selectById(303L)).thenReturn(subjective(303L, "S3"));
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("llm down"));

        Map<String, Object> result = service.grade(1L, new GradeReq(5L, List.of(
                new GradeItem(301L, "作答1"), new GradeItem(302L, "作答2"), new GradeItem(303L, "作答3"))));

        assertEquals(0.0, (double) result.get("score"), 1e-9);   // 全失败 → 0 分
        assertEquals(30.0, (double) result.get("total"), 1e-9);  // total 不缩水
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) result.get("items");
        assertEquals(3, items.size());
        for (Map<String, Object> item : items) {
            assertEquals(Boolean.TRUE, item.get("aiFailed"));    // 逐题标「待复核」
            assertEquals(Boolean.FALSE, item.get("correct"));    // 不再当「错」
            assertEquals(FAIL_COMMENT, item.get("aiComment"));
            assertEquals(0.0, (double) item.get("score"), 1e-9);
        }
        // 前端 aiFailedCount = 过滤 aiFailed 的数量 → 3,顶部黄色提示会显示
        long aiFailedCount = items.stream().filter(i -> Boolean.TRUE.equals(i.get("aiFailed"))).count();
        assertEquals(3, aiFailedCount);
        // 「失败≠答错」:整卷失败也不产生任何错题 / AI 诊断,更不回流复习调度
        verify(reviewService, never()).onGraded(any(), any(), anyBoolean(), any());
        verify(aiDiagnosisMapper, never()).insert(any(AiDiagnosis.class));
    }

    @Test
    void genuineLowAiScoreStillEntersMistakeBook() {
        // AI 正常判 30 分(comment 不是失败占位)→ 应入错题本,证明守卫没有过度抑制
        when(examRecordMapper.selectById(5L)).thenReturn(exam(5L, 1L, 0, LocalDateTime.now()));
        when(paperMapper.selectById(2L)).thenReturn(paper(2L, 1L, 30));
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(paperQuestion(401L, 10, 0)));
        when(examRecordMapper.claim(any(), any(), any(Integer.class), any())).thenReturn(1);
        when(questionMapper.selectById(401L)).thenReturn(subjective(401L, "S4"));
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(chatResponse("{\"score\":30.0,\"comment\":\"要点缺失\"}"));

        Map<String, Object> result = service.grade(1L,
                new GradeReq(5L, List.of(new GradeItem(401L, "作答"))));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) result.get("items");
        Map<String, Object> item = items.get(0);
        assertEquals(3.0, (double) item.get("score"), 1e-9);
        assertEquals(Boolean.FALSE, item.get("aiFailed"));
        assertEquals(Boolean.FALSE, item.get("correct"));
        verify(reviewService).onGraded(eq(1L), eq(401L), eq(false), any());
    }

    private static ChatResponse chatResponse(String content) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(content))));
    }

    private static Question subjective(Long id, String stem) {
        Question q = new Question();
        q.setQuestionId(id);
        q.setQtype(4);
        q.setStem(stem);
        q.setAnswer("参考答案");
        q.setAnalysis("解析");
        return q;
    }

    private static PaperQuestion paperQuestion(Long questionId, int score, int orderNum) {
        PaperQuestion pq = new PaperQuestion();
        pq.setPaperId(2L);
        pq.setQuestionId(questionId);
        pq.setScore(score);
        pq.setOrderNum(orderNum);
        return pq;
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
