package com.rag.news;

import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import com.rag.edu.news.mapper.KnowledgeNewsMapper;
import com.rag.edu.news.service.NewsService;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.mapper.MapperFactoryBean;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/** 同一发布包中的一次性资讯任务，由服务器 timer 调度，不启动 Web 或 AI 服务。 */
@SpringBootConfiguration
@ImportAutoConfiguration({DataSourceAutoConfiguration.class, MybatisPlusAutoConfiguration.class})
@Import(NewsService.class)
public class NewsWorkerApplication {

    @Bean
    MapperFactoryBean<KnowledgeNewsMapper> newsMapper(SqlSessionFactory factory) {
        MapperFactoryBean<KnowledgeNewsMapper> mapper = new MapperFactoryBean<>(KnowledgeNewsMapper.class);
        mapper.setSqlSessionFactory(factory);
        return mapper;
    }

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(NewsWorkerApplication.class);
        app.setWebApplicationType(WebApplicationType.NONE);
        try (var context = app.run(args)) {
            int added = context.getBean(NewsService.class).fetchAndSave();
            System.out.printf("NEWS_FETCH_COMPLETED added=%d%n", added);
        }
    }
}
