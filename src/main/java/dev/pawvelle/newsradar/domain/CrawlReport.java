package dev.pawvelle.newsradar.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

public record CrawlReport(List<SourceCrawlResult> results, Instant startedAt, Instant finishedAt) {
    public CrawlReport {
        results = results == null ? List.of() : List.copyOf(results);
        if (startedAt == null || finishedAt == null) {
            throw new IllegalArgumentException("爬取时间不能为空");
        }
    }

    public int newCount() {
        return results.stream().mapToInt(SourceCrawlResult::newCount).sum();
    }

    public boolean hasFailure() {
        return results.stream().anyMatch(result -> !result.success());
    }

    public List<Article> newArticles() {
        return results.stream().flatMap(result -> result.newArticles().stream()).toList();
    }

    public Duration duration() {
        return Duration.between(startedAt, finishedAt);
    }
}
