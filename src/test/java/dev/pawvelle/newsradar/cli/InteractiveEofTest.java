package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.config.SourceDefinition;
import dev.pawvelle.newsradar.domain.Article;
import dev.pawvelle.newsradar.domain.ArticlePage;
import dev.pawvelle.newsradar.domain.CrawlReport;
import dev.pawvelle.newsradar.domain.SearchHit;
import dev.pawvelle.newsradar.domain.SortKey;
import dev.pawvelle.newsradar.domain.StatsReport;
import dev.pawvelle.newsradar.domain.SubscriptionMatch;
import dev.pawvelle.newsradar.service.Radar;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InteractiveEofTest {
    @Test
    void exitsCleanlyWhenInputEnds() {
        for (String input : List.of("", "/exit\n", "/quit\n", "/help\n", "/stats\n", "/list\n", "奖学金\n")) {
            String output = run(input);
            assertTrue(output.contains("资讯雷达"), input);
            assertTrue(output.contains("❯"), input);
            assertTrue(output.contains("再见。"), input);
            assertFalse(output.contains("Exception"), input);
            assertFalse(output.contains("\u001B"), input);
        }
    }

    private static String run(String input) {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(stdout, true, StandardCharsets.UTF_8);
        PrintStream err = new PrintStream(stderr, true, StandardCharsets.UTF_8);
        InteractiveShell shell = new InteractiveShell(
                new EmptyRadar(),
                new LineReader(new java.util.Scanner(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8)),
                new Console(out, err, false)
        );
        shell.run();
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        return stdout.toString(StandardCharsets.UTF_8);
    }

    private static final class EmptyRadar implements Radar {
        @Override
        public CrawlReport crawl(String sourceId) {
            return new CrawlReport(List.of(), Instant.EPOCH, Instant.EPOCH);
        }

        @Override
        public ArticlePage list(String sourceId, int page, int size) {
            return new ArticlePage(List.of(new Article(
                    1, "https://example.com/a", "标题", "demo", "示例",
                    LocalDate.of(2024, 1, 1), Instant.EPOCH, "", ""
            )), 1, size, 1);
        }

        @Override
        public List<SearchHit> search(String query, SortKey sort, int limit) {
            return List.of();
        }

        @Override
        public Optional<Article> find(long id) {
            return Optional.empty();
        }

        @Override
        public List<SourceDefinition> sources() {
            return List.of();
        }

        @Override
        public void setSourceEnabled(String id, boolean enabled) {
        }

        @Override
        public SourceDefinition addSource(SourceDefinition source) {
            return source;
        }

        @Override
        public List<String> subscriptions() {
            return List.of();
        }

        @Override
        public boolean addSubscription(String keyword) {
            return true;
        }

        @Override
        public boolean removeSubscription(String keyword) {
            return false;
        }

        @Override
        public List<SubscriptionMatch> matches(List<dev.pawvelle.newsradar.domain.Article> articles) {
            return List.of();
        }

        @Override
        public StatsReport stats() {
            return new StatsReport(0, 0, 0, 0, null, List.of(), List.of(), List.of());
        }

        @Override
        public Path export(String format, Path out) {
            return Path.of("data", "news-radar.md");
        }

        @Override
        public Path configPath() {
            return Path.of("config", "sources.json");
        }

        @Override
        public Path databasePath() {
            return Path.of("data", "news-radar.db");
        }

        @Override
        public void close() {
        }
    }
}
