package dev.pawvelle.newsradar.domain;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 已归档的文章。标识为 0 表示尚未写入数据库。
 */
public record Article(
        long id,
        String canonicalUrl,
        String title,
        String sourceId,
        String sourceName,
        LocalDate publishDate,
        Instant crawledAt,
        String summary,
        String body
) {
    public Article {
        canonicalUrl = canonicalUrl == null ? "" : canonicalUrl;
        title = title == null ? "" : title;
        sourceId = sourceId == null ? "" : sourceId;
        sourceName = sourceName == null ? "" : sourceName;
        summary = summary == null ? "" : summary;
        body = body == null ? "" : body;
        if (crawledAt == null) {
            throw new IllegalArgumentException("抓取时间不能为空");
        }
    }

    public Article withId(long newId) {
        return new Article(newId, canonicalUrl, title, sourceId, sourceName, publishDate, crawledAt, summary, body);
    }
}
