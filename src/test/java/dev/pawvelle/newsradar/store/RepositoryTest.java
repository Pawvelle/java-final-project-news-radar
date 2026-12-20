package dev.pawvelle.newsradar.store;

import dev.pawvelle.newsradar.domain.Article;
import dev.pawvelle.newsradar.domain.SearchHit;
import dev.pawvelle.newsradar.domain.SortKey;
import dev.pawvelle.newsradar.util.Urls;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepositoryTest {
    private SqliteDatabase database;
    private ArticleRepository articles;
    private SubscriptionRepository subscriptions;

    @BeforeEach
    void setUp() throws Exception {
        database = new SqliteDatabase(Files.createTempDirectory("news-radar").resolve("radar.db"));
        articles = new ArticleRepository(database);
        subscriptions = new SubscriptionRepository(database);
    }

    @AfterEach
    void tearDown() {
        database.close();
    }

    @Test
    void deduplicatesCanonicalUrlAndKeepsOriginalRow() {
        Article first = articles.insertIfAbsent(article(
                "https://Example.com/a/",
                "原标题",
                "通知",
                LocalDate.of(2024, 1, 1),
                "",
                ""
        )).orElseThrow();
        assertTrue(articles.insertIfAbsent(article(
                "https://example.com/a",
                "新标题",
                "通知",
                LocalDate.of(2024, 2, 1),
                "",
                ""
        )).isEmpty());

        Article stored = articles.find(first.id()).orElseThrow();
        assertEquals("原标题", stored.title());
        assertEquals(1, articles.count(null));
        assertEquals("https://example.com/a", Urls.canonical("https://Example.com/a#section"));
    }

    @Test
    void failedWriteDoesNotEraseExistingArticles() {
        Article kept = articles.insertIfAbsent(article(
                "https://example.com/kept",
                "保留",
                "通知",
                LocalDate.of(2024, 1, 1),
                "",
                ""
        )).orElseThrow();

        assertThrows(StorageException.class, () -> database.transaction(() -> {
            articles.insertIfAbsent(article(
                    "https://example.com/lost",
                    "不应留下",
                    "通知",
                    LocalDate.of(2024, 1, 2),
                    "",
                    ""
            ));
            throw new SQLException("read error");
        }));

        assertEquals(1, articles.count(null));
        assertTrue(articles.exists(kept.canonicalUrl()));
        assertFalse(articles.exists("https://example.com/lost"));
        assertEquals("保留", articles.find(kept.id()).orElseThrow().title());
    }

    @Test
    void searchesWithAndSemanticsCaseFoldAndSorts() {
        articles.insertIfAbsent(article(
                "https://example.com/1",
                "国家奖学金通知",
                "通知",
                LocalDate.of(2024, 1, 1),
                "请同学们申请",
                "材料另行公布"
        ));
        articles.insertIfAbsent(article(
                "https://example.com/2",
                "元旦放假",
                "新闻",
                LocalDate.of(2024, 6, 1),
                "",
                "奖学金发放时间另行通知"
        ));
        articles.insertIfAbsent(article(
                "https://example.com/3",
                "Java 讲座",
                "通知",
                LocalDate.of(2024, 7, 1),
                "",
                "欢迎参加"
        ));

        List<SearchHit> scholarship = articles.search(List.of("奖学金"), SortKey.RELEVANCE, 20);
        assertEquals(List.of("国家奖学金通知", "元旦放假"), scholarship.stream().map(hit -> hit.article().title()).toList());
        assertTrue(scholarship.get(0).score() > scholarship.get(1).score());

        List<SearchHit> both = articles.search(List.of("奖学金", "放假"), SortKey.RELEVANCE, 20);
        assertEquals(List.of("元旦放假"), both.stream().map(hit -> hit.article().title()).toList());

        List<SearchHit> byDate = articles.search(List.of("通知"), SortKey.DATE, 20);
        assertEquals(List.of("Java 讲座", "元旦放假", "国家奖学金通知"),
                byDate.stream().map(hit -> hit.article().title()).toList());

        List<SearchHit> java = articles.search(List.of("java"), SortKey.RELEVANCE, 20);
        assertEquals(1, java.size());
        assertEquals("Java 讲座", java.get(0).article().title());
        assertEquals(List.of("java"), java.get(0).matchedKeywords());
    }

    @Test
    void subscriptionsAreCaseInsensitiveAndOrdered() {
        assertTrue(subscriptions.add("b"));
        assertTrue(subscriptions.add("A"));
        assertFalse(subscriptions.add("a"));
        assertFalse(subscriptions.add("  "));
        assertEquals(List.of("A", "b"), subscriptions.list());
        assertTrue(subscriptions.remove("a"));
        assertEquals(List.of("b"), subscriptions.list());
        assertFalse(subscriptions.remove("a"));
    }

    @Test
    void ftsIndexIsAvailableForLongerKeywords() {
        assertTrue(database.fts());
        articles.insertIfAbsent(article(
                "https://example.com/body",
                "普通标题",
                "来源甲",
                LocalDate.of(2024, 4, 4),
                "",
                "正文里才有奖学金三个字"
        ));
        List<SearchHit> hits = articles.search(List.of("奖学金"), SortKey.RELEVANCE, 10);
        assertEquals(1, hits.size());
        assertTrue(hits.get(0).matchedKeywords().contains("奖学金"));
    }

    private static Article article(String url, String title, String source, LocalDate date, String summary, String body) {
        return new Article(
                0,
                Urls.canonical(url),
                title,
                "src",
                source,
                date,
                Instant.parse("2024-12-20T00:00:00Z"),
                summary,
                body
        );
    }
}
