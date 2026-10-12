package com.rag.edu;

import com.rag.news.NewsWorkerApplication;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;
import org.mybatis.spring.mapper.ClassPathMapperScanner;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.type.classreading.CachingMetadataReaderFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationScanTest {

    @Test
    void domainPackagesRetainWebComponentsAndMybatisMappersWithoutScanningWorker() throws Exception {
        assertThat(RagEduApplication.class.getAnnotation(SpringBootApplication.class).scanBasePackages()).isEmpty();
        String rootPackage = RagEduApplication.class.getPackageName();
        Set<String> expectedMappers = new HashSet<>();
        Set<String> expectedComponents = new HashSet<>();
        var readerFactory = new CachingMetadataReaderFactory();
        for (var resource : new PathMatchingResourcePatternResolver()
                .getResources("classpath*:" + rootPackage.replace('.', '/') + "/**/*.class")) {
            var metadata = readerFactory.getMetadataReader(resource).getAnnotationMetadata();
            String name = metadata.getClassName();
            if (metadata.isInterface() && name.contains(".mapper.") && name.endsWith("Mapper")) {
                expectedMappers.add(name);
            }
            if (metadata.isAnnotated(Service.class.getName()) || metadata.isAnnotated(RestController.class.getName())) {
                expectedComponents.add(name);
            }
        }

        var registered = new DefaultListableBeanFactory();
        var mapperScanner = new ClassPathMapperScanner(registered);
        mapperScanner.registerFilters();
        MapperScan mapperScan = RagEduApplication.class.getAnnotation(MapperScan.class);
        mapperScanner.scan(mapperScan.value());
        Set<String> actualMappers = new HashSet<>();
        for (String name : registered.getBeanDefinitionNames()) {
            var arguments = registered.getBeanDefinition(name).getConstructorArgumentValues().getGenericArgumentValues();
            if (!arguments.isEmpty()) {
                Object mapper = arguments.get(0).getValue();
                actualMappers.add(mapper instanceof Class<?> type ? type.getName() : mapper.toString());
            }
        }
        assertThat(expectedMappers).isNotEmpty();
        assertThat(actualMappers).containsExactlyInAnyOrderElementsOf(expectedMappers);

        Set<String> scanned = new ClassPathScanningCandidateComponentProvider(true)
                .findCandidateComponents(rootPackage).stream()
                .map(bean -> bean.getBeanClassName()).collect(Collectors.toSet());
        assertThat(scanned).containsAll(expectedComponents).doesNotContain(NewsWorkerApplication.class.getName());
        assertThat(expectedComponents.stream().map(name -> name.split("\\.")[3]).collect(Collectors.toSet()))
                .contains("system", "course", "knowledge", "exam", "learning", "community", "news", "project", "admin");
    }
}
