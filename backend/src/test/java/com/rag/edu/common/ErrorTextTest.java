package com.rag.edu.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * 对外文案收敛的核心契约:用户可见 message 只含固定场景词,绝不携带原始异常片段。
 */
class ErrorTextTest {

    @Test
    void returnsFixedSceneTextAndNeverLeaksRawException() {
        Exception raw = new RuntimeException(
                "connect to http://llm.internal:8080 failed: apiKey=sk-secret; SQL: SELECT * FROM doc_chunk");

        String message = ErrorText.of("大模型调用失败", raw);

        assertEquals("大模型调用失败,请稍后重试", message);
        assertFalse(message.contains("http"));
        assertFalse(message.contains("apiKey"));
        assertFalse(message.contains("sk-secret"));
        assertFalse(message.contains("SQL"));
        assertFalse(message.contains("doc_chunk"));
        assertFalse(message.contains("Exception"));
    }

    @Test
    void contextFieldsGoToLogOnlyNotIntoUserText() {
        String message = ErrorText.of("资料入库失败", new RuntimeException("boom"), "resourceId=7", "title=讲义");

        assertEquals("资料入库失败,请稍后重试", message);
        assertFalse(message.contains("resourceId"));
        assertFalse(message.contains("boom"));
    }

    @Test
    void toleratesNullException() {
        assertEquals("文档解析失败,请稍后重试", ErrorText.of("文档解析失败", null));
    }
}
