package com.rag.news;

import com.rag.edu.news.mapper.KnowledgeNewsMapper;
import com.rag.edu.news.service.NewsService;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.TaskScheduler;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class NewsWorkerApplicationTest {

    @Test
    void workerBuildsUsableMapperWithoutWebAiRedisOrInternalScheduler() {
        new ApplicationContextRunner()
                .withUserConfiguration(NewsWorkerApplication.class)
                .withBean(DataSource.class, () -> mock(DataSource.class))
                .withPropertyValues("news.rss-feeds=测试源|科技|https://example.com/rss")
                .run(context -> {
                    assertThat(context).hasNotFailed()
                            .hasSingleBean(SqlSessionFactory.class)
                            .hasSingleBean(KnowledgeNewsMapper.class)
                            .hasSingleBean(NewsService.class)
                            .doesNotHaveBean(ChatModel.class)
                            .doesNotHaveBean(VectorStore.class)
                            .doesNotHaveBean(RedisTemplate.class)
                            .doesNotHaveBean(TaskScheduler.class);
                });
    }
}
