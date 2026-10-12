package com.rag.edu.learning.service.review;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 掌握度评分单测:确定性公式,重点验证"低置信上限"能挡住"蒙对即掌握"。
 */
class MasteryScorerTest {

    @Test
    void noHistoryMeansNoMastery() {
        assertEquals(0.0, MasteryScorer.score(List.of()), 1e-9);
        assertEquals(0.0, MasteryScorer.score(null), 1e-9);
        assertFalse(MasteryScorer.isMastered(List.of()));
    }

    @Test
    void singleCorrectAnswerIsCappedBelowThreshold() {
        // 蒙对一次:原始加权正确率是 1.0,但置信上限压到 0.5 → 不判掌握
        assertEquals(0.5, MasteryScorer.score(List.of(true)), 1e-9);
        assertFalse(MasteryScorer.isMastered(List.of(true)));
    }

    @Test
    void twoCorrectAnswersReachThresholdButNoFurther() {
        assertEquals(0.8, MasteryScorer.score(List.of(true, true)), 1e-9);
        assertTrue(MasteryScorer.isMastered(List.of(true, true)));
    }

    @Test
    void threeCorrectAnswersAreFullyMastered() {
        assertEquals(1.0, MasteryScorer.score(List.of(true, true, true)), 1e-9);
    }

    @Test
    void recentWrongAnswerDropsScoreBelowThreshold() {
        // 近 3 次:对、对、错 → 权重 .85/.95/1.0,错在最近 → (0.85+0.95)/2.8
        assertEquals(1.8 / 2.8, MasteryScorer.score(List.of(true, true, false)), 1e-9);
        assertFalse(MasteryScorer.isMastered(List.of(true, true, false)));
    }

    @Test
    void onlyTheMostRecentWindowCounts() {
        // 早期错很多,但最近 5 次全对 → 窗口只看最近 5 次
        List<Boolean> history = new ArrayList<>(List.of(false, false, false, false, false));
        history.addAll(List.of(true, true, true, true, true));

        assertEquals(1.0, MasteryScorer.score(history), 1e-9);
        assertTrue(MasteryScorer.isMastered(history));
    }

    @Test
    void weightsAlignToTheTailOfTheWindow() {
        // 只有 2 条历史时用权重尾部(.95/1.0),不是头部(.5/.7):
        // 尾对齐 [false,true] = 1.0/1.95 ≈ 0.513,头对齐 = 0.7/1.2 ≈ 0.583;
        // 尾对齐 [true,false] = 0.95/1.95 ≈ 0.487,头对齐 = 0.5/1.2 ≈ 0.417。
        // 两条断言共同锁住"越近权重越高"的语义(任一条错对齐方式即失败)。
        assertEquals(1.0 / 1.95, MasteryScorer.score(List.of(false, true)), 1e-9);
        assertEquals(0.95 / 1.95, MasteryScorer.score(List.of(true, false)), 1e-9);
    }
}
