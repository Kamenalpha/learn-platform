package com.rag.edu.learning.service.review;

import java.util.List;

/**
 * 掌握度评分:纯函数,确定性、零 LLM、可单测。
 *
 * <p>刻意不用大模型判"是否掌握":LLM 判定不可复现、有配额成本,且无法在论文里给出公式;
 * 更关键的是模型故障会污染学习状态——"AI 评分失败 ≠ 学生答错"这条既有共识同样适用于此。
 *
 * <p>两项设计:
 * <ol>
 *   <li><b>近期加权</b>:越近的作答权重越高,反映"最近是否还会错",而非历史平均。</li>
 *   <li><b>低置信上限</b>:作答次数少时不允许给出高掌握度,防止"蒙对一次即判定掌握"。</li>
 * </ol>
 */
public final class MasteryScorer {

    /** 判定已掌握的阈值。 */
    public static final double THRESHOLD = 0.8;

    /** 近期加权权重(由旧到新),长度即参与评分的最近作答窗口。 */
    static final double[] RECENCY_WEIGHTS = {0.5, 0.7, 0.85, 0.95, 1.0};

    /** 参与评分的最近作答条数。 */
    public static final int WINDOW = RECENCY_WEIGHTS.length;

    /** 作答 1 次时的掌握度上限:一次答对不足以证明掌握。 */
    static final double CAP_ONE_ATTEMPT = 0.5;
    /** 作答 2 次时的掌握度上限。 */
    static final double CAP_TWO_ATTEMPTS = 0.8;

    private MasteryScorer() {
    }

    /**
     * 计算掌握度。{@code history} 按时间由旧到新;只取最近 {@link #WINDOW} 条。
     *
     * @return 0~1 的掌握度;无历史时返回 0
     */
    public static double score(List<Boolean> history) {
        if (history == null || history.isEmpty()) {
            return 0;
        }
        int n = Math.min(history.size(), WINDOW);
        List<Boolean> recent = history.subList(history.size() - n, history.size());
        // 权重与窗口尾部对齐:作答 3 次时用最后 3 个权重,而非从头取
        int offset = WINDOW - n;
        double weighted = 0;
        double weightSum = 0;
        for (int i = 0; i < n; i++) {
            double w = RECENCY_WEIGHTS[offset + i];
            weighted += w * (Boolean.TRUE.equals(recent.get(i)) ? 1 : 0);
            weightSum += w;
        }
        double raw = weightSum == 0 ? 0 : weighted / weightSum;
        return Math.min(raw, confidenceCap(history.size()));
    }

    /** 是否达到已掌握阈值。 */
    public static boolean isMastered(List<Boolean> history) {
        return score(history) >= THRESHOLD;
    }

    private static double confidenceCap(int attempts) {
        if (attempts <= 1) {
            return CAP_ONE_ATTEMPT;
        }
        if (attempts == 2) {
            return CAP_TWO_ATTEMPTS;
        }
        return 1.0;
    }
}
