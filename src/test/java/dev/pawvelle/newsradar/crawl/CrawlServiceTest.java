package dev.pawvelle.newsradar.crawl;

import dev.pawvelle.newsradar.config.SourceDefinition;
import dev.pawvelle.newsradar.config.SourceType;
import dev.pawvelle.newsradar.domain.SourceCrawlResult;
import dev.pawvelle.newsradar.fetch.FetchException;
import dev.pawvelle.newsradar.fetch.PageFetcher;
import dev.pawvelle.newsradar.parse.FeedParser;
import dev.pawvelle.newsradar.parse.HtmlDetailParser;
import dev.pawvelle.newsradar.parse.HtmlListParser;
import dev.pawvelle.newsradar.store.ArticleRepository;
import dev.pawvelle.newsradar.store.SqliteDatabase;
import dev.pawvelle.newsradar.support.Fixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrawlServiceTest {
    private SqliteDatabase database;

    @AfterEach
    void tearDown() {
        if (database != null) {
            database.close();
        }
    }

    @Test
    void stopsWhenAPageHasNoNewUrlsAndFetchesDetailsOnce() throws Exception {
        RecordingFetcher fetcher = new RecordingFetcher();
        fetcher.pages.put("https://example.com/list.htm", list("https://example.com/a", "https://example.com/b"));
        fetcher.pages.put("https://example.com/list2.htm", list("https://example.com/b", "https://example.com/c"));
        fetcher.pages.put("https://example.com/list3.htm", list("https://example.com/d"));
        fetcher.pages.put("https://example.com/a", "<div class=\"content\">甲的正文值班</div>");
        fetcher.pages.put("https://example.com/b", "<div class=\"content\">乙的正文</div>");
        fetcher.pages.put("https://example.com/c", "<div class=\"content\">丙的正文</div>");
        ArticleRepository repository = repository();
        CrawlService service = service(fetcher, repository, 2);

        List<SourceCrawlResult> first = service.crawl(List.of(html("news", 3)));
        assertTrue(first.get(0).success());
        assertEquals(4, first.get(0).newCount());
        assertTrue(fetcher.requested.contains("https://example.com/list3.htm"));
        assertEquals("甲的正文值班", repository.find(first.get(0).newArticles().get(0).id()).orElseThrow().body());
        assertTrue(repository.find(first.get(0).newArticles().get(0).id()).orElseThrow().summary().contains("甲的正文值班"));

        fetcher.requested.clear();
        List<SourceCrawlResult> second = service.crawl(List.of(html("news", 3)));
        assertTrue(second.get(0).success());
        assertEquals(0, second.get(0).newCount());
        assertTrue(fetcher.requested.contains("https://example.com/list.htm"));
        assertFalse(fetcher.requested.contains("https://example.com/list2.htm"));
        assertFalse(fetcher.requested.contains("https://example.com/a"));
    }

    @Test
    void collapsesDuplicateUrlsOnTheSamePage() throws Exception {
        RecordingFetcher fetcher = new RecordingFetcher();
        fetcher.pages.put("https://example.com/list.htm", list("https://example.com/a", "https://example.com/a#share"));
        fetcher.pages.put("https://example.com/a", "<div class=\"content\">同一篇</div>");
        ArticleRepository repository = repository();
        SourceCrawlResult created = service(fetcher, repository, 1).crawl(List.of(html("news", 1))).get(0);
        assertEquals(1, created.newCount());
        assertEquals(2, created.fetchedCount());
        assertEquals(1, repository.count(null));
    }

    @Test
    void keepsExternalDetailFailuresInsideTheSource() throws Exception {
        RecordingFetcher fetcher = new RecordingFetcher();
        fetcher.pages.put("https://example.com/list.htm", """
                <ul>
                  <li class="news"><a href="https://mp.weixin.qq.com/s/abc">微信</a><span class="date">2024-12-18</span></li>
                  <li class="news"><a href="https://example.com/ok">正常</a><span class="date">2024-12-19</span></li>
                </ul>
                """);
        fetcher.pages.put("https://mp.weixin.qq.com/s/abc", Fixtures.text("weixin.html"));
        fetcher.failures.add("https://example.com/ok");
        ArticleRepository repository = repository();

        SourceCrawlResult result = service(fetcher, repository, 2).crawl(List.of(html("news", 1))).get(0);

        assertTrue(result.success());
        assertEquals(2, result.newCount());
        assertTrue(result.newArticles().stream().anyMatch(article -> article.canonicalUrl().contains("weixin") && article.body().isBlank()));
        assertTrue(result.newArticles().stream().anyMatch(article -> article.canonicalUrl().endsWith("/ok") && article.body().isBlank()));
        assertEquals(2, repository.count(null));
    }

    @Test
    void isolatesAFailingSourceFromAHealthyOne() throws Exception {
        RecordingFetcher fetcher = new RecordingFetcher();
        fetcher.failures.add("https://broken.example/feed");
        fetcher.pages.put("https://healthy.example/feed", Fixtures.text("sample.rss"));
        ArticleRepository repository = repository();
        SourceDefinition broken = feed("broken", "https://broken.example/feed");
        SourceDefinition healthy = feed("healthy", "https://healthy.example/feed");

        List<SourceCrawlResult> results = service(fetcher, repository, 2).crawl(List.of(broken, healthy));

        assertFalse(results.get(0).success());
        assertTrue(results.get(0).error().contains("故意失败"));
        assertEquals(0, results.get(0).newCount());
        assertTrue(results.get(1).success());
        assertEquals(2, results.get(1).newCount());
        assertEquals(2, repository.count(null));
    }

    @Test
    void emptyFirstPageFailsTheSource() throws Exception {
        RecordingFetcher fetcher = new RecordingFetcher();
        fetcher.pages.put("https://example.com/list.htm", "<html><body></body></html>");
        SourceCrawlResult result = service(fetcher, repository(), 1).crawl(List.of(html("news", 2))).get(0);

        assertFalse(result.success());
        assertTrue(result.error().contains("没有解析到文章"));
        assertEquals(0, result.newCount());
    }

    @Test
    void limitsInFlightFetches() throws Exception {
        CountDownLatch entered = new CountDownLatch(2);
        AtomicInteger inFlight = new AtomicInteger();
        AtomicInteger max = new AtomicInteger();
        PageFetcher fetcher = url -> {
            int now = inFlight.incrementAndGet();
            max.accumulateAndGet(now, Math::max);
            entered.countDown();
            try {
                if (!entered.await(2, TimeUnit.SECONDS)) {
                    throw new FetchException("未能同时进入抓取", false);
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new FetchException("中断", false);
            } finally {
                inFlight.decrementAndGet();
            }
            return Fixtures.text("sample.atom");
        };
        ArticleRepository repository = repository();
        List<SourceCrawlResult> results = service(fetcher, repository, 2).crawl(List.of(
                feed("one", "https://example.com/one"),
                feed("two", "https://example.com/two")
        ));

        assertTrue(results.stream().allMatch(SourceCrawlResult::success));
        assertEquals(2, max.get());
    }

    private ArticleRepository repository() throws Exception {
        database = new SqliteDatabase(Files.createTempDirectory("news-radar-crawl").resolve("radar.db"));
        return new ArticleRepository(database);
    }

    private static CrawlService service(PageFetcher fetcher, ArticleRepository repository, int concurrency) {
        return new CrawlService(
                fetcher,
                repository,
                new HtmlListParser(),
                new HtmlDetailParser(),
                new FeedParser(),
                concurrency,
                0,
                Clock.fixed(Instant.parse("2024-12-20T00:00:00Z"), ZoneOffset.UTC)
        );
    }

    private static SourceDefinition html(String id, int pages) {
        return new SourceDefinition(
                id, id, SourceType.HTML, true,
                "https://example.com/list.htm",
                "https://example.com/list{page}.htm",
                pages,
                "li.news", "a", "a", ".date", "", ".content", true
        );
    }

    private static SourceDefinition feed(String id, String url) {
        return new SourceDefinition(
                id, id, SourceType.FEED, true, url, "", 1,
                "", "", "", "", "", "", false
        );
    }

    private static String list(String... urls) {
        StringBuilder builder = new StringBuilder("<ul>");
        int index = 0;
        for (String url : urls) {
            index++;
            builder.append("<li class=\"news\"><a href=\"").append(url).append("\">标题").append(index)
                    .append("</a><span class=\"date\">2024-01-0").append(index).append("</span></li>");
        }
        builder.append("</ul>");
        return builder.toString();
    }

    private static final class RecordingFetcher implements PageFetcher {
        private final ConcurrentHashMap<String, String> pages = new ConcurrentHashMap<>();
        private final Set<String> failures = ConcurrentHashMap.newKeySet();
        private final Set<String> requested = ConcurrentHashMap.newKeySet();

        @Override
        public String fetch(String url) {
            requested.add(url);
            if (failures.contains(url)) {
                throw new FetchException("故意失败", false);
            }
            String body = pages.get(url);
            if (body == null) {
                throw new FetchException("没有页面 " + url, false);
            }
            return body;
        }
    }
}
