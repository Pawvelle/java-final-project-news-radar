package dev.pawvelle.newsradar.domain;

import java.time.Instant;
import java.util.List;

public record StatsReport(
        int articleCount,
        int sourceCount,
        int enabledCount,
        int subscriptionCount,
        LastCrawl lastCrawl,
        List<SourceCount> sources,
        List<KeywordCount> keywords,
        List<Article> recent
) {
    public StatsReport {
        sources = sources == null ? List.of() : List.copyOf(sources);
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
        recent = recent == null ? List.of() : List.copyOf(recent);
    }

    public record SourceCount(String sourceId, String name, long count) {
    }

    public record KeywordCount(String keyword, long count) {
    }

    public record LastCrawl(Instant finishedAt, boolean success, int newCount, int failedSources) {
    }
}
