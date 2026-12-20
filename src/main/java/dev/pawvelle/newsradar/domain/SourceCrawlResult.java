package dev.pawvelle.newsradar.domain;

import java.time.Duration;
import java.util.List;

public record SourceCrawlResult(
        String sourceId,
        String sourceName,
        boolean success,
        int fetchedCount,
        int newCount,
        Duration duration,
        String error,
        List<Article> newArticles
) {
    public SourceCrawlResult {
        sourceId = sourceId == null ? "" : sourceId;
        sourceName = sourceName == null ? "" : sourceName;
        duration = duration == null ? Duration.ZERO : duration;
        error = error == null ? "" : error;
        newArticles = newArticles == null ? List.of() : List.copyOf(newArticles);
    }

    public static SourceCrawlResult success(String sourceId,
                                            String sourceName,
                                            int fetchedCount,
                                            int newCount,
                                            Duration duration,
                                            List<Article> newArticles) {
        return new SourceCrawlResult(sourceId, sourceName, true, fetchedCount, newCount, duration, "", newArticles);
    }

    public static SourceCrawlResult failure(String sourceId,
                                            String sourceName,
                                            int fetchedCount,
                                            int newCount,
                                            Duration duration,
                                            String error,
                                            List<Article> newArticles) {
        return new SourceCrawlResult(sourceId, sourceName, false, fetchedCount, newCount, duration, error, newArticles);
    }
}
