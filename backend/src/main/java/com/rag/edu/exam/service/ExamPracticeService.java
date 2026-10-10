package com.rag.edu.exam.service;

import com.rag.edu.course.entity.KnowledgePoint;
import com.rag.edu.course.mapper.KnowledgePointMapper;
import com.rag.edu.course.service.CourseAccessService;
import com.rag.edu.exam.entity.ExamAnswer;
import com.rag.edu.exam.entity.ExamRecord;
import com.rag.edu.exam.entity.Mistake;
import com.rag.edu.exam.entity.Paper;
import com.rag.edu.exam.entity.PaperQuestion;
import com.rag.edu.exam.entity.Question;
import com.rag.edu.exam.mapper.ExamAnswerMapper;
import com.rag.edu.exam.mapper.ExamRecordMapper;
import com.rag.edu.exam.mapper.ExamSourceMapper;
import com.rag.edu.exam.mapper.MistakeMapper;
import com.rag.edu.exam.mapper.PaperMapper;
import com.rag.edu.exam.mapper.PaperQuestionMapper;
import com.rag.edu.exam.mapper.QuestionMapper;
import com.rag.edu.knowledge.entity.DocResource;
import com.rag.edu.learning.entity.AiDiagnosis;
import com.rag.edu.learning.mapper.AiDiagnosisMapper;
import com.rag.edu.learning.service.ReviewService;
import com.rag.edu.learning.service.StudyLogService;
import com.rag.edu.system.service.QuotaService;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rag.edu.common.BizException;
import com.rag.edu.common.ErrorText;
import com.rag.edu.common.OptionsCodec;
import com.rag.edu.exam.dto.QuestionDtos.AiGradeResult;
import com.rag.edu.exam.dto.QuestionDtos.GeneratedQuestion;
import com.rag.edu.exam.dto.QuestionDtos.GenerateReq;
import com.rag.edu.exam.dto.QuestionDtos.GradeReq;
import com.rag.edu.exam.dto.QuestionDtos.GradeItem;
import com.rag.edu.exam.dto.QuestionDtos.QuestionVO;
import com.rag.edu.learning.service.review.ReviewScheduler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import org.springframework.core.ParameterizedTypeReference;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 出题模拟:依据 教材块/用户重点/样卷 自动生成题目;客观题自动判分,主观题 AI 评分;错题入错题本.
 */
@Slf4j
@Service
public class ExamPracticeService {

    private static final int MAX_SOURCE_CHARS = 4000;
    /** 试卷/题目出处扩展值:3=变式训练(原枚举 0教材块 1用户重点 2样卷) */
    static final int SOURCE_VARIANT = 3;

    /**
     * AI 判分降级时的评语文案与判定前缀。产出(aiGrade)与消费(grade 的错题守卫、
     * recordAiDiagnosis)必须共用这两个常量——此前是三处字面量,任一处改字即静默失配:
     * 守卫失效会把「AI 失败」当「答错」写入错题本,或把占位文案当真实诊断写进学习画像。
     */
    private static final String AI_FAIL_PREFIX = "AI评分失败";
    private static final String AI_FAIL_COMMENT = AI_FAIL_PREFIX + ",可重试评分";
    // ponytail:固定30分钟容忍模型慢应答,每题续租;进程中断后到期可恢复,更短恢复需配置供应商超时。
    private static final int GRADING_LEASE_MINUTES = 30;

    private final ChatClient chatClient;
    private final ExamSourceMapper sourceMapper;
    private final QuestionMapper questionMapper;
    private final PaperMapper paperMapper;
    private final PaperQuestionMapper paperQuestionMapper;
    private final ExamRecordMapper examRecordMapper;
    private final ExamAnswerMapper examAnswerMapper;
    private final MistakeMapper mistakeMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final AiDiagnosisMapper aiDiagnosisMapper;
    private final StudyLogService studyLogService;
    private final CourseAccessService courseAccessService;
    private final QuotaService quotaService;
    private final ReviewService reviewService;
    private final TransactionTemplate transactions;

    public ExamPracticeService(ChatModel chatModel, ExamSourceMapper sourceMapper,
                               QuestionMapper questionMapper, PaperMapper paperMapper,
                               PaperQuestionMapper paperQuestionMapper, ExamRecordMapper examRecordMapper,
                               ExamAnswerMapper examAnswerMapper, MistakeMapper mistakeMapper,
                               KnowledgePointMapper knowledgePointMapper, AiDiagnosisMapper aiDiagnosisMapper,
                               StudyLogService studyLogService, CourseAccessService courseAccessService,
                               QuotaService quotaService, ReviewService reviewService, TransactionTemplate transactions) {
        this.chatClient = ChatClient.builder(chatModel).build();
        this.sourceMapper = sourceMapper;
        this.questionMapper = questionMapper;
        this.paperMapper = paperMapper;
        this.paperQuestionMapper = paperQuestionMapper;
        this.examRecordMapper = examRecordMapper;
        this.examAnswerMapper = examAnswerMapper;
        this.mistakeMapper = mistakeMapper;
        this.knowledgePointMapper = knowledgePointMapper;
        this.aiDiagnosisMapper = aiDiagnosisMapper;
        this.studyLogService = studyLogService;
        this.courseAccessService = courseAccessService;
        this.quotaService = quotaService;
        this.reviewService = reviewService;
        this.transactions = transactions;
    }

    public Map<String, Object> generate(Long userId, GenerateReq req) {
        if (req == null) {
            throw new BizException("出题参数不能为空");
        }
        quotaService.checkQuota(userId, QuotaService.GENERATE);
        int sourceType = req.sourceType() == null ? 0 : req.sourceType();
        if ((sourceType != 0 && sourceType != 2)
                || (req.difficulty() != null && (req.difficulty() < 1 || req.difficulty() > 3))
                || (req.qtypes() != null && req.qtypes().stream().anyMatch(t -> t == null || t < 0 || t > 4))) {
            throw new BizException("出题出处、题型或难度不合法");
        }
        if (sourceType != 1) {
            courseAccessService.requireManagedCourse(req.courseId(), userId);
            if (req.resourceId() != null) {
                DocResource resource = courseAccessService.requireManagedResource(req.resourceId(), userId);
                if (!Objects.equals(resource.getCourseId(), req.courseId())) {
                    throw new BizException("资料不属于所选课程");
                }
            }
        }
        String material = gatherMaterial(userId, req);
        if (material.isBlank()) {
            throw new BizException("素材不足,无法出题");
        }
        int count = req.count() == null || req.count() < 1 ? 5 : Math.min(req.count(), 20);
        int difficulty = req.difficulty() == null ? 1 : req.difficulty();
        String qtypes = req.qtypes() == null || req.qtypes().isEmpty() ? "单选、多选、判断、填空、简答" : joinTypes(req.qtypes());

        String prompt = """
                你是命题助手。请根据下面的【学习材料】生成 %d 道题目,题型为:%s,难度%d(1简单2中等3难)。
                要求:题型编号0单选1多选2判断3填空4简答;选择题选项按A、B顺序以"A.内容"形式提供;
                答案格式——选择题填字母(单选"A",多选"A,B");判断题填"对"或"错";填空/简答填参考答案文本;每题附解析。
                学习材料:
                %s
                """.formatted(count, qtypes, difficulty, material);

        List<GeneratedQuestion> items;
        try {
            items = chatClient.prompt().user(prompt).call()
                    .entity(new ParameterizedTypeReference<List<GeneratedQuestion>>() {
                    });
        } catch (Exception e) {
            throw new BizException(ErrorText.of("大模型出题失败", e, "userId=" + userId));
        }
        if (items == null || items.isEmpty()) {
            throw new BizException("生成题目为空,请重试");
        }
        quotaService.record(userId, QuotaService.GENERATE);
        validateGenerated(items, count);
        return transactions.execute(status -> {
            List<Question> questions = new ArrayList<>();
            for (GeneratedQuestion item : items) {
                Question q = new Question();
                q.setOwnerId(userId);
                q.setResourceId(req.resourceId());
                q.setQtype(item.qtype() == null ? 0 : item.qtype());
                q.setStem(item.stem());
                q.setOptions(serializeOptions(item.options()));
                q.setAnswer(item.answer() == null ? "" : item.answer());
                q.setAnalysis(item.analysis() == null ? "" : item.analysis());
                q.setDifficulty(item.difficulty() == null ? difficulty : item.difficulty());
                q.setSourceType(req.sourceType() == null ? 0 : req.sourceType());
                questionMapper.insert(q);
                questions.add(q);
            }
            if (questions.isEmpty()) {
                throw new BizException("生成题目为空,请重试");
            }

            // 自动组卷
            Paper paper = new Paper();
            paper.setUserId(userId);
            paper.setTitle("自动试卷 · " + LocalDateTime.now().toLocalDate());
            paper.setSourceType(req.sourceType() == null ? 0 : req.sourceType());
            paper.setDifficulty(difficulty);
            paper.setTotalScore(questions.size() * 10);
            paper.setDurationMin(30);
            paperMapper.insert(paper);
            int order = 0;
            for (Question q : questions) {
                PaperQuestion pq = new PaperQuestion();
                pq.setPaperId(paper.getPaperId());
                pq.setQuestionId(q.getQuestionId());
                pq.setScore(10);
                pq.setOrderNum(order++);
                paperQuestionMapper.insert(pq);
            }
            return Map.of("paperId", paper.getPaperId(), "title", paper.getTitle(),
                    "questions", questions.stream().map(this::toVO).toList());
        });
    }

    public Map<String, Object> paperDetail(Long paperId, Long userId) {
        Paper paper = paperMapper.selectById(paperId);
        if (paper == null || !Objects.equals(paper.getUserId(), userId)) {
            throw new BizException(404, "试卷不存在");
        }
        List<PaperQuestion> pqs = paperQuestionMapper.selectList(new LambdaQueryWrapper<PaperQuestion>()
                .eq(PaperQuestion::getPaperId, paperId).orderByAsc(PaperQuestion::getOrderNum));
        List<Question> questions = new ArrayList<>();
        for (PaperQuestion pq : pqs) {
            Question q = questionMapper.selectById(pq.getQuestionId());
            if (q != null) {
                questions.add(q);
            }
        }
        return Map.of("paper", paper, "questions", questions.stream().map(this::toVO).toList());
    }

    /** 开始一次正式考试，答案只保留在服务端。 */
    @Transactional
    public Map<String, Object> start(Long userId, Long paperId) {
        Paper paper = requireOwnedPaper(paperId, userId);
        LocalDateTime startedAt = LocalDateTime.now();
        ExamRecord exam = new ExamRecord();
        exam.setUserId(userId);
        exam.setPaperId(paperId);
        exam.setStartTime(startedAt);
        exam.setScore(0.0);
        exam.setStatus(0);
        examRecordMapper.insert(exam);

        Integer durationMin = paper.getDurationMin() == null ? 0 : paper.getDurationMin();
        return map("examId", exam.getExamId(), "paperId", paperId, "title", paper.getTitle(),
                "startTime", startedAt, "deadline", durationMin > 0 ? startedAt.plusMinutes(durationMin) : null,
                "durationMin", durationMin, "questions", loadPaperQuestions(paperId).stream()
                        .map(PaperQuestion::getQuestionId).map(questionMapper::selectById)
                        .filter(Objects::nonNull).map(this::toVO).toList());
    }

    /** 交卷先短事务保存原作答,模型评分在事务外;最终结果与复习回流再原子落库。 */
    public Map<String, Object> grade(Long userId, GradeReq req) {
        if (req == null || req.examId() == null) {
            throw new BizException("考试记录ID不能为空");
        }
        ExamRecord exam = requireOwnedExam(req.examId(), userId);
        if (!Objects.equals(exam.getStatus(), 0)) {
            throw new BizException(Objects.equals(exam.getStatus(), 2) ? "考试已截止"
                    : "考试已交卷,请勿重复提交");
        }
        Paper paper = requireOwnedPaper(exam.getPaperId(), userId);
        List<PaperQuestion> pqs = loadPaperQuestions(paper.getPaperId());
        Set<Long> questionIds = new HashSet<>();
        for (PaperQuestion pq : pqs) {
            questionIds.add(pq.getQuestionId());
        }
        Map<Long, String> submitted = new HashMap<>();
        for (GradeItem item : req.answers() == null ? List.<GradeItem>of() : req.answers()) {
            if (item == null || item.questionId() == null) {
                throw new BizException("作答题目ID不能为空");
            }
            if (!questionIds.contains(item.questionId())) {
                throw new BizException("提交内容包含不属于该试卷的题目");
            }
            if (submitted.containsKey(item.questionId())) {
                throw new BizException("同一道题不能重复提交");
            }
            String answer = item.userAnswer() == null ? "" : item.userAnswer();
            if (answer.length() > 10000) {
                throw new BizException("单题作答不能超过10000字");
            }
            submitted.put(item.questionId(), answer);
        }
        LocalDateTime endedAt = LocalDateTime.now();
        int durationMin = paper.getDurationMin() == null ? 0 : paper.getDurationMin();
        if (exam.getStartTime() == null) {
            throw new BizException("考试尚未开始");
        }
        LocalDateTime deadline = durationMin > 0 ? exam.getStartTime().plusMinutes(durationMin) : null;
        if (deadline != null && endedAt.isAfter(deadline)) {
            if (claimExam(exam.getExamId(), userId, 2, deadline) == 0) {
                throw new BizException("考试已交卷,请勿重复提交");
            }
            return map("examId", exam.getExamId(), "status", "expired", "message", "考试已截止",
                    "startTime", exam.getStartTime(), "endTime", deadline);
        }
        for (PaperQuestion pq : pqs) {
            if (questionMapper.selectById(pq.getQuestionId()) == null) {
                throw new BizException("试卷题目已缺失,请重新生成试卷");
            }
        }
        String token = UUID.randomUUID().toString();
        List<ExamAnswer> answers = transactions.execute(status -> {
            if (examRecordMapper.beginGrading(exam.getExamId(), userId, endedAt, token,
                    endedAt.plusMinutes(GRADING_LEASE_MINUTES)) == 0) {
                throw new BizException("考试已交卷,请勿重复提交");
            }
            List<ExamAnswer> saved = new ArrayList<>();
            for (PaperQuestion pq : pqs) {
                ExamAnswer ea = new ExamAnswer();
                ea.setExamId(exam.getExamId());
                ea.setQuestionId(pq.getQuestionId());
                ea.setUserAnswer(submitted.getOrDefault(pq.getQuestionId(), ""));
                examAnswerMapper.insert(ea);
                saved.add(ea);
            }
            long seconds = Math.max(0, Duration.between(exam.getStartTime(), endedAt).toSeconds());
            studyLogService.logStudy(userId, 1, null, (int) Math.min(Integer.MAX_VALUE, seconds));
            return saved;
        });
        exam.setEndTime(endedAt);
        return gradeSaved(userId, exam, token, answers, pqs);
    }

    /** 只重评已保存的未评分作答,失败/崩溃恢复不能换答案或重复回流成功的题。 */
    public Map<String, Object> retryGrading(Long userId, Long examId) {
        ExamRecord exam = requireOwnedExam(examId, userId);
        LocalDateTime now = LocalDateTime.now();
        String token = UUID.randomUUID().toString();
        if (examRecordMapper.resumeGrading(examId, userId, token,
                now.plusMinutes(GRADING_LEASE_MINUTES), now) == 0) {
            throw new BizException("当前没有可重试的评分,或评分仍在进行中");
        }
        try {
            List<ExamAnswer> answers = examAnswerMapper.selectList(new LambdaQueryWrapper<ExamAnswer>()
                    .eq(ExamAnswer::getExamId, examId));
            return gradeSaved(userId, exam, token, answers, loadPaperQuestions(exam.getPaperId()));
        } catch (RuntimeException e) {
            examRecordMapper.releaseGrading(examId, userId, token);
            throw e;
        }
    }

    private Map<String, Object> gradeSaved(Long userId, ExamRecord exam, String token,
                                          List<ExamAnswer> answers, List<PaperQuestion> pqs) {
        try {
            for (ExamAnswer ea : answers) {
                if (ea.getIsCorrect() != null || ea.getAiScore() != null) {
                    continue;
                }
                Question q = questionMapper.selectById(ea.getQuestionId());
                if (q == null) {
                    throw new BizException("试卷题目已缺失,无法恢复评分");
                }
                if (q.getQtype() != null && q.getQtype() >= 0 && q.getQtype() <= 2) {
                    boolean correct = q.getAnswer() != null && !q.getAnswer().isBlank()
                            && normalize(q.getQtype(), q.getAnswer()).equals(normalize(q.getQtype(), ea.getUserAnswer()));
                    ea.setIsCorrect(correct ? 1 : 0);
                } else {
                    quotaService.checkQuota(userId, QuotaService.GRADE);
                    AiGradeResult grade = aiGrade(userId, q, ea.getUserAnswer());
                    ea.setAiScore(grade == null ? null : grade.score());
                    ea.setAiComment(grade == null ? AI_FAIL_COMMENT : grade.comment());
                }
                // 逐题短事务保存成功结果及其唯一一次回流,后续额度/服务失败不会丢掉已评题。
                transactions.executeWithoutResult(status -> {
                    if (examRecordMapper.renewGrading(exam.getExamId(), userId, token,
                            LocalDateTime.now().plusMinutes(GRADING_LEASE_MINUTES)) == 0) {
                        throw new BizException("评分已由其他请求接管,请刷新结果");
                    }
                    examAnswerMapper.updateById(ea);
                    if (ea.getIsCorrect() != null) {
                        if (q.getAnswer() != null && !q.getAnswer().isBlank()) {
                            reviewService.onGraded(userId, q.getQuestionId(), ea.getIsCorrect() == 1, LocalDateTime.now());
                        }
                    } else if (ea.getAiScore() != null) {
                        reviewService.onGraded(userId, q.getQuestionId(), ea.getAiScore() >= 60, LocalDateTime.now());
                        recordAiDiagnosis(userId, q, ea);
                    }
                });
            }
            Map<String, Object> result = resultOf(exam, answers, pqs);
            double score = (double) result.get("score");
            transactions.executeWithoutResult(status -> {
                // 先锁住并校验评分租约,失效的旧工作者不能写结果或推进复习状态。
                if (examRecordMapper.finishGrading(exam.getExamId(), userId, token, score) == 0) {
                    throw new BizException("评分已由其他请求接管,请刷新结果");
                }
            });
            return result;
        } catch (RuntimeException e) {
            // 原作答已持久化,释放租约让恢复接口可以立即重试;绝不退回可修改作答的status=0。
            examRecordMapper.releaseGrading(exam.getExamId(), userId, token);
            throw e;
        }
    }

    public Map<String, Object> examResult(Long examId, Long userId) {
        ExamRecord exam = requireOwnedExam(examId, userId);
        if (!Objects.equals(exam.getStatus(), 1)) {
            boolean retry = Objects.equals(exam.getStatus(), 3)
                    && (exam.getGradingUntil() == null || !exam.getGradingUntil().isAfter(LocalDateTime.now()));
            return map("examId", examId, "status", Objects.equals(exam.getStatus(), 3) ? "grading"
                            : Objects.equals(exam.getStatus(), 2) ? "expired" : "in_progress",
                    "startTime", exam.getStartTime(), "endTime", exam.getEndTime(), "canRetry", retry);
        }
        List<ExamAnswer> answers = examAnswerMapper.selectList(new LambdaQueryWrapper<ExamAnswer>()
                .eq(ExamAnswer::getExamId, examId));
        return resultOf(exam, answers, loadPaperQuestions(exam.getPaperId()));
    }

    private Map<String, Object> resultOf(ExamRecord exam, List<ExamAnswer> answers, List<PaperQuestion> pqs) {
        Map<Long, ExamAnswer> byQuestion = new HashMap<>();
        answers.forEach(a -> byQuestion.put(a.getQuestionId(), a));
        List<Map<String, Object>> items = new ArrayList<>();
        double total = 0, got = 0;
        boolean canRetry = false;
        for (int i = 0; i < pqs.size(); i++) {
            PaperQuestion pq = pqs.get(i);
            Question q = questionMapper.selectById(pq.getQuestionId());
            ExamAnswer ea = byQuestion.get(pq.getQuestionId());
            if (q == null || ea == null) {
                continue;
            }
            int full = pq.getScore() == null ? 10 : pq.getScore();
            total += full;
            boolean subjective = q.getQtype() == null || q.getQtype() > 2 || q.getQtype() < 0;
            boolean failed = subjective && ea.getAiScore() == null;
            boolean correct = subjective ? !failed && ea.getAiScore() >= 60 : Objects.equals(ea.getIsCorrect(), 1);
            Object score;
            if (subjective) {
                score = full * (failed ? 0 : ea.getAiScore()) / 100.0;
            } else {
                score = correct ? full : 0;
            }
            got += ((Number) score).doubleValue();
            Map<String, Object> item = map("order", i + 1, "questionId", q.getQuestionId(), "qtype", q.getQtype(),
                    "stem", q.getStem(), "options", parseOptions(q.getOptions()), "userAnswer", ea.getUserAnswer(),
                    "correctAnswer", q.getAnswer(), "analysis", q.getAnalysis(), "correct", correct, "score", score);
            if (subjective) {
                item.put("aiFailed", failed);
                item.put("aiComment", ea.getAiComment());
                item.put("aiScore", ea.getAiScore());
                canRetry |= failed;
            }
            items.add(item);
        }
        return map("examId", exam.getExamId(), "status", "submitted", "score", Math.round(got * 10) / 10.0,
                "total", total, "startTime", exam.getStartTime(), "endTime", exam.getEndTime(), "items", items,
                "canRetry", canRetry);
    }

    private ExamRecord requireOwnedExam(Long examId, Long userId) {
        ExamRecord exam = examId == null ? null : examRecordMapper.selectById(examId);
        if (exam == null || !Objects.equals(exam.getUserId(), userId)) {
            throw new BizException(404, "考试记录不存在");
        }
        return exam;
    }

    private int claimExam(Long examId, Long userId, int status, LocalDateTime endTime) {
        return examRecordMapper.claim(examId, userId, status, endTime);
    }

    /**
     * AI 评分后沉淀学情观察(画像页"AI 诊断"数据源)。
     * ref_id 唯一键防重;AI 评分失败或未挂知识点以外的任何失败只告警,不影响判分主流程。
     */
    void recordAiDiagnosis(Long userId, Question q, ExamAnswer ea) {
        String comment = ea.getAiComment();
        if (comment == null || comment.isBlank() || comment.startsWith(AI_FAIL_PREFIX)) {
            return;
        }
        try {
            AiDiagnosis d = new AiDiagnosis();
            d.setUserId(userId);
            d.setKpId(q.getKpId());
            d.setSourceType(0);
            d.setContent(comment.length() > 500 ? comment.substring(0, 500) : comment);
            d.setRefId(ea.getExamAnswerId());
            aiDiagnosisMapper.insert(d);
        } catch (Exception e) {
            log.warn("AI 学情观察写入失败: {}", e.getMessage());
        }
    }

    private Paper requireOwnedPaper(Long paperId, Long userId) {
        Paper paper = paperMapper.selectById(paperId);
        if (paper == null || !Objects.equals(paper.getUserId(), userId)) {
            throw new BizException(404, "试卷不存在");
        }
        return paper;
    }

    private List<PaperQuestion> loadPaperQuestions(Long paperId) {
        return paperQuestionMapper.selectList(new LambdaQueryWrapper<PaperQuestion>()
                .eq(PaperQuestion::getPaperId, paperId).orderByAsc(PaperQuestion::getOrderNum));
    }

    private AiGradeResult aiGrade(Long userId, Question q, String userAnswer) {
        String prompt = """
                你是阅卷老师。请给下面学生的作答打分(0-100,含小数),并给一句评语。
                题目:%s  参考答案:%s  学生答案:%s
                """.formatted(q.getStem(), q.getAnswer(), userAnswer == null ? "" : userAnswer);
        try {
            AiGradeResult result = chatClient.prompt().user(prompt).call().entity(AiGradeResult.class);
            quotaService.record(userId, QuotaService.GRADE);
            if (result == null || result.score() == null || !Double.isFinite(result.score())
                    || result.score() < 0 || result.score() > 100
                    || result.comment() == null || result.comment().isBlank()) {
                throw new IllegalArgumentException("AI评分结果缺失或超出范围");
            }
            return result;
        } catch (Exception e) {
            log.warn("{}: {}", AI_FAIL_COMMENT, e.getMessage());
            return null;
        }
    }

    public List<Map<String, Object>> listExams(Long userId) {
        List<ExamRecord> list = examRecordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getUserId, userId).orderByDesc(ExamRecord::getCreateTime));
        return list.stream().map(e -> {
            Paper p = paperMapper.selectById(e.getPaperId());
            int durationMin = p == null || p.getDurationMin() == null ? 0 : p.getDurationMin();
            if (Objects.equals(e.getStatus(), 0) && durationMin > 0 && e.getStartTime() != null) {
                LocalDateTime deadline = e.getStartTime().plusMinutes(durationMin);
                if (LocalDateTime.now().isAfter(deadline) && claimExam(e.getExamId(), userId, 2, deadline) == 1) {
                    e.setStatus(2);
                    e.setEndTime(deadline);
                }
            }
            return map("examId", e.getExamId(), "title", p == null ? "" : p.getTitle(),
                    "score", e.getScore(), "status", e.getStatus(), "startTime", e.getStartTime(),
                    "endTime", e.getEndTime(), "durationMin", durationMin,
                    "sourceType", p == null ? null : p.getSourceType());
        }).toList();
    }

    public List<Map<String, Object>> mistakes(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        List<Mistake> list = mistakeMapper.selectList(new LambdaQueryWrapper<Mistake>()
                .eq(Mistake::getUserId, userId).eq(Mistake::getMastered, 0).orderByDesc(Mistake::getLastWrongTime));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Mistake m : list) {
            Question q = questionMapper.selectById(m.getQuestionId());
            result.add(map("mistakeId", m.getMistakeId(), "questionId", m.getQuestionId(),
                    "stem", q == null ? "" : q.getStem(), "answer", q == null ? "" : q.getAnswer(),
                    "analysis", q == null ? "" : q.getAnalysis(), "wrongCount", m.getWrongCount(),
                    // 复习调度状态(派生值):due 待复习 / retrying 巩固中 / scheduled 已排期
                    "status", ReviewScheduler.status(Objects.equals(m.getMastered(), 1),
                            m.getStreak() == null ? 0 : m.getStreak(), m.getNextReviewTime(), now),
                    "stage", m.getReviewStage() == null ? 0 : m.getReviewStage(),
                    "nextReviewTime", m.getNextReviewTime()));
        }
        return result;
    }

    /** 手动标记已掌握。带 user_id 条件的原子更新:越权与不存在的 id 同一条路径返回 404。 */
    public void masterMistake(Long userId, Long mistakeId) {
        if (mistakeId == null || mistakeMapper.markMastered(mistakeId, userId) == 0) {
            throw new BizException(404, "错题不存在");
        }
    }

    /**
     * 错题变式训练:取原题+该生最近一次错误作答+解析,生成同考点变式题并自动组成轻量练习卷
     * (sourceType=3 变式训练,不限时)。变式题以原题为锚,不走知识库检索。
     */
    public Map<String, Object> generateVariants(Long userId, Long mistakeId) {
        Mistake mistake = mistakeMapper.selectById(mistakeId);
        if (mistake == null || !Objects.equals(mistake.getUserId(), userId)) {
            throw new BizException(404, "错题不存在");
        }
        Question origin = questionMapper.selectById(mistake.getQuestionId());
        if (origin == null) {
            throw new BizException(404, "原题已不存在");
        }
        String kpName = null;
        if (origin.getKpId() != null) {
            KnowledgePoint kp = knowledgePointMapper.selectById(origin.getKpId());
            kpName = kp == null ? null : kp.getKpName();
        }
        String lastWrongAnswer = findLastWrongAnswer(userId, origin.getQuestionId());

        String prompt = """
                你是命题助手。下面是一道学生做错的【原题】和他的【错误作答】。请围绕同一考点生成 3 道变式题:
                改变数字/情境/问法,但考点、题型和难度与原题保持一致,不得重复原题。
                要求:选择题选项按A、B顺序以"A.内容"形式提供;答案格式——选择题填字母(单选"A",多选"A,B");判断题填"对"或"错";
                填空/简答填参考答案文本;每题附解析,解析需针对学生原来的错误点讲解。
                原题(题型%d,难度%d):%s
                选项:%s
                参考答案:%s
                解析:%s
                知识点:%s
                学生错误作答:%s
                """.formatted(nullSafe(origin.getQtype()), nullSafe(origin.getDifficulty()), origin.getStem(),
                origin.getOptions() == null ? "无" : origin.getOptions(),
                origin.getAnswer() == null ? "无" : origin.getAnswer(),
                origin.getAnalysis() == null ? "无" : origin.getAnalysis(),
                kpName == null ? "未标注" : kpName,
                lastWrongAnswer == null ? "无记录" : lastWrongAnswer);

        quotaService.checkQuota(userId, QuotaService.GENERATE);
        List<GeneratedQuestion> items = requestVariants(prompt);
        quotaService.record(userId, QuotaService.GENERATE);
        validateGenerated(items, 3);
        String paperTitle = "变式训练 · " + (kpName != null ? kpName : truncate(origin.getStem(), 16));
        return transactions.execute(status -> {
            List<Question> questions = new ArrayList<>();
            for (GeneratedQuestion item : items == null ? List.<GeneratedQuestion>of() : items) {
                if (item == null || item.stem() == null || item.stem().isBlank()) {
                    continue;
                }
                Question q = new Question();
                q.setOwnerId(userId);
                q.setResourceId(origin.getResourceId());
                q.setKpId(origin.getKpId());
                q.setQtype(item.qtype() == null ? origin.getQtype() : item.qtype());
                q.setStem(item.stem());
                q.setOptions(serializeOptions(item.options()));
                q.setAnswer(item.answer() == null ? "" : item.answer());
                q.setAnalysis(item.analysis() == null ? "" : item.analysis());
                q.setDifficulty(item.difficulty() == null ? origin.getDifficulty() : item.difficulty());
                q.setSourceType(SOURCE_VARIANT);
                questionMapper.insert(q);
                questions.add(q);
            }
            if (questions.isEmpty()) {
                throw new BizException("变式题生成失败,请重试");
            }

            Paper paper = new Paper();
            paper.setUserId(userId);
            paper.setTitle(paperTitle);
            paper.setSourceType(SOURCE_VARIANT);
            paper.setDifficulty(origin.getDifficulty());
            paper.setTotalScore(questions.size() * 10);
            paper.setDurationMin(0);
            paperMapper.insert(paper);
            int order = 0;
            for (Question q : questions) {
                PaperQuestion pq = new PaperQuestion();
                pq.setPaperId(paper.getPaperId());
                pq.setQuestionId(q.getQuestionId());
                pq.setScore(10);
                pq.setOrderNum(order++);
                paperQuestionMapper.insert(pq);
            }
            return map("paperId", paper.getPaperId(), "title", paper.getTitle(),
                    "questions", questions.stream().map(this::toVO).toList());
        });
    }

    /** 结构化输出生成变式题(LLM 调用收口,便于单测覆写) */
    List<GeneratedQuestion> requestVariants(String prompt) {
        try {
            return chatClient.prompt().user(prompt).call()
                    .entity(new ParameterizedTypeReference<List<GeneratedQuestion>>() {
                    });
        } catch (Exception e) {
            throw new BizException(ErrorText.of("大模型出题失败", e));
        }
    }

    /** 该生这道题最近一次"判错"的作答内容;无记录返回 null */
    private String findLastWrongAnswer(Long userId, Long questionId) {
        List<ExamRecord> records = examRecordMapper.selectList(new LambdaQueryWrapper<ExamRecord>()
                .eq(ExamRecord::getUserId, userId).orderByDesc(ExamRecord::getCreateTime).last("LIMIT 50"));
        for (ExamRecord r : records) {
            ExamAnswer ea = examAnswerMapper.selectOne(new LambdaQueryWrapper<ExamAnswer>()
                    .eq(ExamAnswer::getExamId, r.getExamId())
                    .eq(ExamAnswer::getQuestionId, questionId)
                    .eq(ExamAnswer::getIsCorrect, 0)
                    .isNotNull(ExamAnswer::getUserAnswer)
                    .orderByDesc(ExamAnswer::getCreateTime)
                    .last("LIMIT 1"));
            if (ea != null && !ea.getUserAnswer().isBlank()) {
                return ea.getUserAnswer();
            }
        }
        return null;
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }

    private int nullSafe(Integer v) {
        return v == null ? 0 : v;
    }

    private String gatherMaterial(Long userId, GenerateReq req) {
        int sourceType = req.sourceType() == null ? 0 : req.sourceType();
        StringBuilder sb = new StringBuilder();
        if (sourceType == 1) {
            List<String> kps = sourceMapper.userKeypoints(userId, 30);
            kps.forEach(k -> sb.append(k).append('\n'));
        } else {
            List<Map<String, Object>> chunks = sourceMapper.courseChunks(
                    userId, req.courseId(), req.resourceId(), 100);
            for (Map<String, Object> c : chunks) {
                Object content = c.get("content");
                if (content != null) {
                    sb.append(content).append('\n');
                }
            }
        }
        String s = sb.toString();
        return s.length() > MAX_SOURCE_CHARS ? s.substring(0, MAX_SOURCE_CHARS) : s;
    }

    private QuestionVO toVO(Question q) {
        return new QuestionVO(q.getQuestionId(), q.getQtype(), q.getStem(), parseOptions(q.getOptions()),
                q.getDifficulty(), q.getSourceType());
    }

    /** 选项数组序列化为 JSON 字符串落库(选择题);非选择题为 null */
    String serializeOptions(List<String> options) {
        return OptionsCodec.serialize(options);
    }

    private List<String> parseOptions(String json) {
        return OptionsCodec.parse(json);
    }

    private String joinTypes(List<Integer> types) {
        StringBuilder sb = new StringBuilder();
        String[] names = {"单选", "多选", "判断", "填空", "简答"};
        for (Integer t : types) {
            if (t >= 0 && t < names.length) {
                sb.append(names[t]).append('、');
            }
        }
        return sb.length() > 0 ? sb.substring(0, sb.length() - 1) : "单选、多选、判断、填空、简答";
    }

    private String normalize(Integer qtype, String s) {
        String value = s == null ? "" : s.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        return Objects.equals(qtype, 1) ? String.join(",", new TreeSet<>(Arrays.asList(value.split("[,，、]")))) : value;
    }

    private void validateGenerated(List<GeneratedQuestion> items, int maxCount) {
        if (items == null || items.isEmpty() || items.size() > maxCount) {
            throw new BizException("生成题目数量不合法,请重试");
        }
        for (GeneratedQuestion item : items) {
            if (item == null || item.stem() == null || item.stem().isBlank() || item.stem().length() > 10000
                    || item.qtype() == null || item.qtype() < 0 || item.qtype() > 4
                    || item.answer() == null || item.answer().isBlank()
                    || (item.difficulty() != null && (item.difficulty() < 1 || item.difficulty() > 3))) {
                throw new BizException("生成题目缺少有效题型或参考答案,请重试");
            }
            if (item.qtype() <= 1) {
                List<String> options = item.options();
                if (options == null || options.size() < 2 || options.size() > 26
                        || options.stream().anyMatch(o -> o == null || o.isBlank())) {
                    throw new BizException("生成选择题缺少有效选项,请重试");
                }
                for (int i = 0; i < options.size(); i++) {
                    if (!options.get(i).strip().matches("(?i)" + (char) ('A' + i) + "[.、:：)）\\s].+")) {
                        throw new BizException("生成选择题的选项编号不合法,请重试");
                    }
                }
                String answer = normalize(item.qtype(), item.answer());
                if (!answer.matches(item.qtype() == 0 ? "[A-Z]" : "[A-Z](,[A-Z])*")
                        || Arrays.stream(answer.split(",")).anyMatch(a -> a.charAt(0) - 'A' >= options.size())) {
                    throw new BizException("生成选择题的答案与选项不匹配,请重试");
                }
            } else if (item.qtype() == 2 && !Set.of("对", "错").contains(item.answer().strip())) {
                throw new BizException("生成判断题的答案不合法,请重试");
            }
        }
    }

    /** 构建 Map<String,Object>(避免 Map.of 混合类型泛型不变性问题) */
    private Map<String, Object> map(Object... kvs) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kvs.length; i += 2) {
            m.put((String) kvs[i], kvs[i + 1]);
        }
        return m;
    }
}
