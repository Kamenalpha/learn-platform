package com.rag.edu.knowledge.service;

import com.rag.edu.common.BizException;
import com.rag.edu.config.RagProperties;
import com.rag.edu.knowledge.dto.KbDtos.KbConfig;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class KbConfigServiceTest {
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final HashOperations<String, Object, Object> hashes = mock(HashOperations.class);
    private final RagProperties props = new RagProperties();
    private final KbConfigService service = new KbConfigService(redis, props);

    @Test
    void redisFailureUsesDeploymentDefaultsForSingleRoundRag() {
        when(redis.opsForHash()).thenThrow(new RuntimeException("redis down"));
        KbConfig config = service.get();
        assertEquals(props.getDefaultTopK(), config.topK());
        assertEquals(props.getChunkSize(), config.chunkSize());
    }

    @Test
    void invalidCoupledChunkSettingsCannotBeStored() {
        when(redis.opsForHash()).thenReturn(hashes);
        when(hashes.entries(anyString())).thenReturn(Map.of("chunkSize", "500", "chunkOverlap", "50"));
        assertThrows(BizException.class, () -> service.update(new KbConfig(null, null, null, 500, null, null)));
        assertThrows(BizException.class, () -> service.update(new KbConfig(0, Double.NaN, null, null, null, null)));
        verify(hashes, never()).putAll(anyString(), anyMap());
    }
}
