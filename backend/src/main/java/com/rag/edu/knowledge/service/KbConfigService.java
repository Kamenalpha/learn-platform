package com.rag.edu.knowledge.service;

import com.rag.edu.config.RagProperties;
import com.rag.edu.common.BizException;
import com.rag.edu.knowledge.dto.KbDtos.KbConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.util.Map;

/**
 * 检索参数配置(相似度阈值、召回数量、分块大小等)。
 * 存储在 Redis Hash 中,未配置时回落到 application.yml 默认值。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class KbConfigService {

    public static final String KEY = "rag:kb:config";

    private final StringRedisTemplate redis;
    private final RagProperties props;

    public KbConfig get() {
        KbConfig def = new KbConfig(props.getDefaultTopK(), props.getDefaultThreshold(),
                props.getChunkSize(), props.getChunkOverlap(), "", true);
        try {
            var entries = redis.opsForHash().entries(KEY);
            String topK = (String) entries.get("topK");
            String threshold = (String) entries.get("similarityThreshold");
            String chunkSize = (String) entries.get("chunkSize");
            String overlap = (String) entries.get("chunkOverlap");
            String suffix = (String) entries.get("promptSuffix");
            String rerank = (String) entries.get("rerankEnabled");
            KbConfig config = new KbConfig(
                    topK == null ? def.topK() : Integer.parseInt(topK),
                    threshold == null ? def.similarityThreshold() : Double.parseDouble(threshold),
                    chunkSize == null ? def.chunkSize() : Integer.parseInt(chunkSize),
                    overlap == null ? def.chunkOverlap() : Integer.parseInt(overlap),
                    suffix == null ? def.promptSuffix() : suffix,
                    rerank == null ? def.rerankEnabled() : Boolean.parseBoolean(rerank));
            validate(config);
            return config;
        } catch (RuntimeException e) {
            log.warn("RAG运行时配置不可用,使用部署默认值: {}", e.getMessage());
            return def;
        }
    }

    public void update(KbConfig config) {
        KbConfig current = get();
        KbConfig merged = new KbConfig(config.topK() == null ? current.topK() : config.topK(),
                config.similarityThreshold() == null ? current.similarityThreshold() : config.similarityThreshold(),
                config.chunkSize() == null ? current.chunkSize() : config.chunkSize(),
                config.chunkOverlap() == null ? current.chunkOverlap() : config.chunkOverlap(),
                config.promptSuffix() == null ? current.promptSuffix() : config.promptSuffix(),
                config.rerankEnabled() == null ? current.rerankEnabled() : config.rerankEnabled());
        validate(merged);
        redis.opsForHash().putAll(KEY, Map.of(
                "topK", String.valueOf(merged.topK()), "similarityThreshold", String.valueOf(merged.similarityThreshold()),
                "chunkSize", String.valueOf(merged.chunkSize()), "chunkOverlap", String.valueOf(merged.chunkOverlap()),
                "promptSuffix", merged.promptSuffix(), "rerankEnabled", String.valueOf(merged.rerankEnabled())));
    }

    private void validate(KbConfig config) {
        if (config.topK() < 1 || config.topK() > 20 || !Double.isFinite(config.similarityThreshold())
                || config.similarityThreshold() < 0 || config.similarityThreshold() > 1
                || config.chunkSize() < 100 || config.chunkSize() > 5000
                || config.chunkOverlap() < 0 || config.chunkOverlap() >= config.chunkSize()) {
            throw new BizException("RAG参数无效:Top-K为1-20,阈值为0-1,分块为100-5000且重叠小于分块");
        }
    }
}
