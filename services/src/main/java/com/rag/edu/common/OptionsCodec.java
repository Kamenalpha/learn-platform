package com.rag.edu.common;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * 选择题选项的 JSON 编解码。
 * 选项在 question.options 中存为 JSON 数组字符串,出题(写)与复习/作答报告(读)共用同一实现,
 * 避免两处各自解析导致"接口返回字符串、前端当数组用"这类契约错位。
 */
public final class OptionsCodec {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private OptionsCodec() {
    }

    /** 选项数组序列化为 JSON 字符串;空入参返回 null(非选择题)。 */
    public static String serialize(List<String> options) {
        if (options == null || options.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(options);
        } catch (Exception e) {
            return null;
        }
    }

    /** JSON 字符串解析为选项数组;非法输入返回空数组,不抛异常。 */
    public static List<String> parse(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            JsonNode node = MAPPER.readTree(json);
            if (!node.isArray()) {
                return List.of();
            }
            List<String> options = new ArrayList<>();
            node.forEach(option -> options.add(option.asText()));
            return options;
        } catch (Exception e) {
            return List.of();
        }
    }
}
