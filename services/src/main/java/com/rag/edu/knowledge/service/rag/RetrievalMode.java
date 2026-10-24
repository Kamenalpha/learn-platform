package com.rag.edu.knowledge.service.rag;

import com.rag.edu.common.BizException;

import java.util.Locale;

/**
 * 检索模式。生产链路固定 {@link #HYBRID};VECTOR/KEYWORD 只供管理端检索调试做单路对照实验。
 * 三种模式共用同一条流水线(权限过滤、RRF、重排、截断不变),只关闭对应一路召回,
 * 避免为实验复制第二套检索代码。
 */
public enum RetrievalMode {
    /** 向量 + 关键词双路召回,RRF 融合(生产默认) */
    HYBRID,
    /** 仅向量路(Chroma) */
    VECTOR,
    /** 仅关键词路(MySQL ngram 全文索引) */
    KEYWORD;

    /** 解析调试参数:空值为 HYBRID,大小写不敏感,非法值抛业务异常。 */
    public static RetrievalMode parse(String value) {
        if (value == null || value.isBlank()) {
            return HYBRID;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BizException("检索模式只能是 hybrid / vector / keyword");
        }
    }
}
