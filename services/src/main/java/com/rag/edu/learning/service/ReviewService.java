package com.rag.edu.learning.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rag.edu.common.BizException;
import com.rag.edu.common.OptionsCodec;
import com.rag.edu.learning.dto.ReviewDtos.ReviewCard;
import com.rag.edu.learning.dto.ReviewDtos.ReviewFeedback;
import com.rag.edu.learning.dto.ReviewDtos.ReviewQueue;
import com.rag.edu.learning.dto.ReviewDtos.ReviewReveal;
import com.rag.edu.exam.entity.Mistake;
import com.rag.edu.exam.entity.Question;
import com.rag.edu.learning.entity.ReviewLog;
import com.rag.edu.exam.mapper.MistakeMapper;
import com.rag.edu.exam.mapper.QuestionMapper;
import com.rag.edu.learning.mapper.ReviewLogMapper;
import com.rag.edu.learning.service.review.MasteryScorer;
import com.rag.edu.learning.service.review.ReviewScheduler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 复习中心:错题按间隔重复排期复习,掌握与否由确定性调度 + 掌握度裁决判定。
 *
 * <p>职责边界:
 * <ul>
 *   <li>调度数学在 {@link ReviewScheduler}(纯函数)、掌握度在 {@link MasteryScorer}(纯函数),本类只做编排与持久化。</li>
 *   <li>判分回流入口是 {@link #onGraded}:交卷判分与复习自评共用同一套调度,避免两条路径各推一套状态。</li>
 *   <li>本模块不调用大模型、不消耗配额——复习调度是纯本地计算。</li>
 * </ul>
 */
@Slf4j
@Service
public class ReviewService {

    /** 到期队列单页上限:避免"今日到期 200 题"造成的挫败感。 */
    public static final int DUE_LIMIT = 20;

    private final MistakeMapper mistakeMapper;
    private final ReviewLogMapper reviewLogMapper;
    private final QuestionMapper questionMapper;

    public ReviewService(MistakeMapper mistakeMapper, ReviewLogMapper reviewLogMapper,
                         QuestionMapper questionMapper) {
        this.mistakeMapper = mistakeMapper;
        this.reviewLogMapper = reviewLogMapper;
        this.questionMapper = questionMapper;
    }

    /** 到期队列(不含答案,先回忆)。 */
    public ReviewQueue due(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        long dueCount = mistakeMapper.selectCount(dueWrapper(userId, now));
        List<Mistake> mistakes = mistakeMapper.selectList(dueWrapper(userId, now)
                .orderByAsc(Mistake::getNextReviewTime)
                .last("LIMIT " + DUE_LIMIT));
        if (mistakes.isEmpty()) {
            return new ReviewQueue(dueCount, List.of());
        }
        Map<Long, Question> questions = loadQuestions(mistakes);
        List<ReviewCard> cards = new ArrayList<>();
        for (Mistake m : mistakes) {
            Question q = questions.get(m.getQuestionId());
            if (q == null) {
                log.warn("到期错题关联的题目不存在,已跳过: mistakeId={} questionId={}",
                        m.getMistakeId(), m.getQuestionId());
                continue;
            }
            cards.add(new ReviewCard(m.getMistakeId(), m.getQuestionId(), q.getQtype(), q.getStem(),
                    OptionsCodec.parse(q.getOptions()), m.getWrongCount(),
                    statusOf(m, now), nz(m.getReviewStage()), m.getNextReviewTime()));
        }
        return new ReviewQueue(dueCount, cards);
    }

    /** 揭晓答案与解析(校验归属)。 */
    public ReviewReveal reveal(Long userId, Long mistakeId) {
        Mistake m = requireOwnedMistake(userId, mistakeId);
        Question q = questionMapper.selectById(m.getQuestionId());
        if (q == null) {
            throw new BizException(404, "题目已不存在");
        }
        return new ReviewReveal(m.getMistakeId(), m.getQuestionId(), q.getQtype(), q.getStem(),
                OptionsCodec.parse(q.getOptions()), q.getAnswer(), q.getAnalysis(),
                statusOf(m, LocalDateTime.now()));
    }

    /**
     * 复习自评("想起来 / 没想起来")。
     * 用自评而非重新做题判分:低摩擦,且主观题重判会消耗 AI 配额;
     * 连续答错的题由界面引导去用已有的"变式训练"强化,两者互补。
     *
     * <p>事务包住"推进调度 + 写作答日志":两者必须同时生效,否则状态推进了却没有历史,
     * 掌握度会少算一次作答。本方法不调用大模型,不存在长事务占连接的问题。
     */
    @Transactional
    public ReviewFeedback feedback(Long userId, Long mistakeId, boolean correct) {
        Mistake m = requireOwnedMistake(userId, mistakeId);
        LocalDateTime now = LocalDateTime.now();
        ReviewScheduler.State current = stateOf(m);
        ReviewScheduler.State next;
        if (correct) {
            next = scheduleOnCorrect(m, current, now);
        } else {
            next = ReviewScheduler.onWrong(current, now);
        }
        int claimed = mistakeMapper.claimReview(m.getMistakeId(), userId,
                current.stage(), current.streak(),
                next.stage(), next.streak(), next.nextReviewTime(),
                next.mastered() ? 1 : 0, now);
        if (claimed == 0) {
            // 未到期 / 已掌握 / 并发被抢先(连点两次)三者同一条路径:不区分,提示刷新
            throw new BizException("该错题当前无需复习,请刷新后重试");
        }
        writeLog(m, ReviewLog.SOURCE_SELF, correct, now);
        return new ReviewFeedback(
                ReviewScheduler.status(next.mastered(), next.streak(), next.nextReviewTime(), now),
                next.stage(), next.streak(), next.nextReviewTime(), next.mastered());
    }

    /**
     * 判分回流统一收口:交卷逐题判分后调用,替代原先就地写错题本的做法。
     *
     * <p>调用方必须保证 {@code correct} 表达的是"学生确实答错",而不是"没评上分":
     * AI 判分失败不得以 correct=false 调用本方法,否则一次大模型故障会重置已达成的复习状态。
     */
    @Transactional
    public void onGraded(Long userId, Long questionId, boolean correct, LocalDateTime gradedAt) {
        Mistake m = find(userId, questionId);
        if (m == null) {
            if (correct) {
                return; // 从未做错且这次答对 → 无需跟踪
            }
            mistakeMapper.upsertWrong(userId, questionId, gradedAt,
                    gradedAt.plusMinutes(ReviewScheduler.RETRY_DELAY_MINUTES));
            m = find(userId, questionId);
            if (m == null) {
                log.warn("错题入库后回读失败: userId={} questionId={}", userId, questionId);
                return;
            }
            writeLog(m, ReviewLog.SOURCE_EXAM, false, gradedAt);
            return;
        }
        if (correct) {
            if (!Objects.equals(m.getMastered(), 1)
                    && (m.getNextReviewTime() == null || !m.getNextReviewTime().isAfter(gradedAt))) {
                ReviewScheduler.State current = stateOf(m);
                ReviewScheduler.State next = scheduleOnCorrect(m, current, gradedAt);
                // 考试与自评共用到期/期望状态条件,未到期的练习只记表现,不刷间隔档位。
                mistakeMapper.claimReview(m.getMistakeId(), userId, current.stage(), current.streak(),
                        next.stage(), next.streak(), next.nextReviewTime(), next.mastered() ? 1 : 0, gradedAt);
            }
        } else {
            // upsertWrong 同时完成 wrong_count+1 与"再错即拉回队列"(mastered 归 0)
            mistakeMapper.upsertWrong(userId, questionId, gradedAt,
                    gradedAt.plusMinutes(ReviewScheduler.RETRY_DELAY_MINUTES));
        }
        writeLog(m, ReviewLog.SOURCE_EXAM, correct, gradedAt);
    }

    /**
     * 答对后的目标状态:先由调度器提议,再由掌握度裁决复核。
     * 调度器提议毕业时若掌握度不足(如靠蒙对走到顶格),退回顶格长间隔待复习。
     * 历史里显式补上"本次"这条:日志要等 claim 成功后才写,但掌握度必须把本次计入。
     */
    private ReviewScheduler.State scheduleOnCorrect(Mistake m, ReviewScheduler.State current, LocalDateTime now) {
        ReviewScheduler.State proposed = ReviewScheduler.onCorrect(current, now);
        if (!proposed.mastered()) {
            return proposed;
        }
        List<Boolean> history = recentHistory(m.getMistakeId());
        history.add(true);
        if (MasteryScorer.isMastered(history)) {
            return proposed;
        }
        log.debug("掌握度未达阈值,毕业被否决: mistakeId={} score={}",
                m.getMistakeId(), MasteryScorer.score(history));
        return ReviewScheduler.deferGraduation(proposed, now);
    }

    /** 最近若干次作答(由旧到新),掌握度评分的唯一历史来源。 */
    private List<Boolean> recentHistory(Long mistakeId) {
        List<ReviewLog> logs = reviewLogMapper.selectList(new LambdaQueryWrapper<ReviewLog>()
                .eq(ReviewLog::getMistakeId, mistakeId)
                .orderByDesc(ReviewLog::getReviewLogId)
                .last("LIMIT " + MasteryScorer.WINDOW));
        List<Boolean> history = new ArrayList<>(logs.size());
        for (int i = logs.size() - 1; i >= 0; i--) {
            history.add(Objects.equals(logs.get(i).getCorrect(), 1));
        }
        return history;
    }

    private void writeLog(Mistake m, int source, boolean correct, LocalDateTime now) {
        ReviewLog logRow = new ReviewLog();
        logRow.setMistakeId(m.getMistakeId());
        logRow.setUserId(m.getUserId());
        logRow.setSource(source);
        logRow.setCorrect(correct ? 1 : 0);
        logRow.setCreateTime(now);
        reviewLogMapper.insert(logRow);
    }

    /** 到期判据:未掌握,且已到期或从未排期(迁移前的老错题视为从未复习)。 */
    private LambdaQueryWrapper<Mistake> dueWrapper(Long userId, LocalDateTime now) {
        return new LambdaQueryWrapper<Mistake>()
                .eq(Mistake::getUserId, userId)
                .eq(Mistake::getMastered, 0)
                .and(w -> w.isNull(Mistake::getNextReviewTime)
                        .or().le(Mistake::getNextReviewTime, now));
    }

    /** 一次批量取题,避免到期队列逐条查题的 N+1。 */
    private Map<Long, Question> loadQuestions(List<Mistake> mistakes) {
        List<Long> ids = mistakes.stream().map(Mistake::getQuestionId).distinct().toList();
        Map<Long, Question> map = new HashMap<>();
        for (Question q : questionMapper.selectBatchIds(ids)) {
            map.put(q.getQuestionId(), q);
        }
        return map;
    }

    private Mistake requireOwnedMistake(Long userId, Long mistakeId) {
        Mistake m = mistakeId == null ? null : mistakeMapper.selectById(mistakeId);
        if (m == null || !Objects.equals(m.getUserId(), userId)) {
            throw new BizException(404, "错题不存在");
        }
        return m;
    }

    private Mistake find(Long userId, Long questionId) {
        return mistakeMapper.selectOne(new LambdaQueryWrapper<Mistake>()
                .eq(Mistake::getUserId, userId).eq(Mistake::getQuestionId, questionId)
                .last("LIMIT 1"));
    }

    /** 存量数据的列可能为 null(迁移前入库),统一按 0 处理。 */
    private ReviewScheduler.State stateOf(Mistake m) {
        return new ReviewScheduler.State(nz(m.getReviewStage()), nz(m.getStreak()),
                m.getNextReviewTime(), Objects.equals(m.getMastered(), 1));
    }

    private String statusOf(Mistake m, LocalDateTime now) {
        return ReviewScheduler.status(Objects.equals(m.getMastered(), 1), nz(m.getStreak()),
                m.getNextReviewTime(), now);
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }
}
