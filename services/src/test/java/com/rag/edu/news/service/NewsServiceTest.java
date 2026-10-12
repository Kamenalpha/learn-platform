package com.rag.edu.news.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.rag.edu.news.entity.KnowledgeNews;
import com.rag.edu.news.mapper.KnowledgeNewsMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/** HTTP 边界使用 mock，RSS/Atom 与原文仍走真实解析；生产地址校验不因测试放宽。 */
class NewsServiceTest {

    private final KnowledgeNewsMapper mapper = mock(KnowledgeNewsMapper.class);
    private final NewsService service = new NewsService(mapper);
    private final HttpClient http = mock(HttpClient.class);
    private final String baseUrl = "http://8.8.8.8";

    @BeforeEach
    void configureClient() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), KnowledgeNews.class);
        ReflectionTestUtils.setField(service, "http", http);
        feeds("测试源|科技|" + baseUrl + "/feed");
    }

    @Test
    void allFailedFeedsReportFailureInsteadOfSuccessfulZero() throws Exception {
        respond("/failed", 503, "unavailable");
        feeds("失败源|科技|" + baseUrl + "/failed");

        assertThrows(IllegalStateException.class, service::fetchAndSave);
        verify(mapper, never()).insert(any(KnowledgeNews.class));
    }

    @Test
    void noValidFeedConfigurationReportsFailure() {
        feeds("invalid,没有地址|科技|,|科技|http://8.8.8.8/feed");

        assertThrows(IllegalStateException.class, service::fetchAndSave);
        verifyNoInteractions(mapper);
    }

    @Test
    void oneSuccessfulFeedWithExistingItemsIsSuccessfulZeroDespiteOtherFailure() throws Exception {
        respond("/failed", 503, "unavailable");
        respond("/ok", 200, rss("first"));
        feeds("失败源|科技|" + baseUrl + "/failed,正常源|科技|" + baseUrl + "/ok");
        when(mapper.selectCount(any())).thenReturn(1L);

        assertEquals(0, service.fetchAndSave());
        verify(mapper).selectCount(any());
        verify(mapper, never()).insert(any(KnowledgeNews.class));
    }

    @Test
    void concurrentDuplicateDoesNotDiscardLaterItemsFromSameFeed() throws Exception {
        respond("/ok", 200, rss("first", "second"));
        feeds("正常源|科技|" + baseUrl + "/ok");
        when(mapper.selectCount(any())).thenReturn(0L);
        doThrow(new DuplicateKeyException("another worker inserted first"))
                .doReturn(1).when(mapper).insert(any(KnowledgeNews.class));

        assertEquals(1, service.fetchAndSave());
        ArgumentCaptor<KnowledgeNews> inserted = ArgumentCaptor.forClass(KnowledgeNews.class);
        verify(mapper, times(2)).insert(inserted.capture());
        assertEquals(List.of("first", "second"),
                inserted.getAllValues().stream().map(KnowledgeNews::getTitle).toList());
        assertEquals("正文 second", inserted.getAllValues().get(1).getContent());
        assertEquals("正常源", inserted.getAllValues().get(1).getSourceName());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void backfillRetriesBothLegacyNullAndEmptyFailedContent() throws Exception {
        respond("/article", 200, "<article><p>补抓正文</p></article>");
        KnowledgeNews legacy = missingNews(1L, null);
        KnowledgeNews failed = missingNews(2L, "");
        when(mapper.selectList(any())).thenReturn(List.of(legacy, failed));

        assertEquals(2, service.backfillContent());
        ArgumentCaptor<Wrapper<KnowledgeNews>> query = ArgumentCaptor.forClass((Class) Wrapper.class);
        verify(mapper).selectList(query.capture());
        LambdaQueryWrapper<KnowledgeNews> wrapper = (LambdaQueryWrapper<KnowledgeNews>) query.getValue();
        assertTrue(wrapper.getSqlSegment().contains("content IS NULL OR content ="));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(""));
        ArgumentCaptor<KnowledgeNews> updated = ArgumentCaptor.forClass(KnowledgeNews.class);
        verify(mapper, times(2)).updateById(updated.capture());
        assertTrue(updated.getAllValues().stream().allMatch(n -> "补抓正文".equals(n.getContent())));
    }

    @Test
    void refusesNonHttpAndCredentialBearingUrlsBeforeSending() {
        for (String url : List.of("file:///etc/passwd", "ftp://8.8.8.8/feed", "http://user:secret@8.8.8.8/feed")) {
            feeds("非法源|科技|" + url);
            assertThrows(IllegalStateException.class, service::fetchAndSave);
        }
        verifyNoInteractions(http, mapper);
    }

    @Test
    void refusesPrivateAndCloudMetadataAddressesEvenWhenConfigured() {
        for (String host : List.of("127.0.0.1", "10.0.0.1", "169.254.169.254",
                "100.100.100.200", "224.0.0.1", "[fc00::1]")) {
            feeds("内网源|科技|http://" + host + "/feed");
            assertThrows(IllegalStateException.class, service::fetchAndSave);
        }
        verifyNoInteractions(http, mapper);
    }

    @Test
    void redirectRechecksDestinationBeforeSending() throws Exception {
        respond("/start", 302, "", "http://127.0.0.1/secret");
        feeds("测试源|科技|" + baseUrl + "/start");

        assertThrows(IllegalStateException.class, service::fetchAndSave);
        verify(http).send(any(HttpRequest.class), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<InputStream>>any());
        verifyNoInteractions(mapper);
    }

    @Test
    void followsBoundedSameHostRedirectWithRelativeLocation() throws Exception {
        respond("/start", 302, "", "/end");
        respond("/end", 200, rss());
        feeds("测试源|科技|" + baseUrl + "/start");

        assertEquals(0, service.fetchAndSave());
        verify(http, times(2)).send(any(HttpRequest.class), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<InputStream>>any());
    }

    @Test
    void redirectLoopStopsAfterThreeHops() throws Exception {
        respond("/loop", 302, "", "/loop");
        feeds("测试源|科技|" + baseUrl + "/loop");

        assertThrows(IllegalStateException.class, service::fetchAndSave);
        verify(http, times(4)).send(any(HttpRequest.class), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<InputStream>>any());
    }

    @Test
    void oversizedBodyAndNonFeedXmlReportFailure() throws Exception {
        respond("/large", 200, "x".repeat(2 * 1024 * 1024 + 1));
        respond("/html", 200, "<html><body>登录页</body></html>");
        for (String path : List.of("/large", "/html")) {
            feeds("失败源|科技|" + baseUrl + path);
            assertThrows(IllegalStateException.class, service::fetchAndSave);
        }
        verifyNoInteractions(mapper);
    }

    @Test
    void crossHostArticleFallsBackToLinkWithoutSendingAnotherRequest() throws Exception {
        respond("/feed", 200, "<rss><channel><item><title>外站正文</title>"
                + "<link>http://1.1.1.1/article</link></item></channel></rss>");
        when(mapper.selectCount(any())).thenReturn(0L);

        assertEquals(1, service.fetchAndSave());
        ArgumentCaptor<KnowledgeNews> inserted = ArgumentCaptor.forClass(KnowledgeNews.class);
        verify(mapper).insert(inserted.capture());
        assertEquals("", inserted.getValue().getContent());
        verify(http).send(any(HttpRequest.class), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<InputStream>>any());
    }

    private void feeds(String config) {
        ReflectionTestUtils.setField(service, "rssFeeds", config);
    }

    private KnowledgeNews missingNews(long id, String content) {
        KnowledgeNews item = new KnowledgeNews();
        item.setNewsId(id);
        item.setSourceUrl(baseUrl + "/article");
        item.setContent(content);
        return item;
    }

    private String rss(String... titles) {
        StringBuilder xml = new StringBuilder("<rss xmlns:content=\"http://purl.org/rss/1.0/modules/content/\"><channel>");
        for (String title : titles) {
            xml.append("<item><title>").append(title).append("</title><link>")
                    .append("https://example.test/").append(title).append("</link>")
                    .append("<content:encoded><![CDATA[<p>正文 ").append(title)
                    .append("</p>]]></content:encoded></item>");
        }
        return xml.append("</channel></rss>").toString();
    }

    private void respond(String path, int status, String body) throws Exception {
        respond(path, status, body, "");
    }

    @SuppressWarnings("unchecked")
    private void respond(String path, int status, String body, String location) throws Exception {
        when(http.send(argThat(request -> request != null && path.equals(request.uri().getPath())),
                org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<InputStream>>any()))
                .thenAnswer(ignored -> {
                    HttpResponse<InputStream> response = mock(HttpResponse.class);
                    when(response.statusCode()).thenReturn(status);
                    when(response.body()).thenReturn(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
                    when(response.headers()).thenReturn(HttpHeaders.of(
                            location.isEmpty() ? Map.of() : Map.of("Location", List.of(location)), (name, value) -> true));
                    return response;
                });
    }
}
