package dev.pawvelle.newsradar.parse;

import java.time.LocalDate;

public record ParsedItem(
        String title,
        String fetchUrl,
        String canonicalUrl,
        LocalDate publishDate,
        String excerpt,
        String body
) {
    public ParsedItem {
        title = title == null ? "" : title;
        fetchUrl = fetchUrl == null ? "" : fetchUrl;
        canonicalUrl = canonicalUrl == null ? "" : canonicalUrl;
        excerpt = excerpt == null ? "" : excerpt;
        body = body == null ? "" : body;
    }

    public ParsedItem withBody(String newBody) {
        return new ParsedItem(title, fetchUrl, canonicalUrl, publishDate, excerpt, newBody == null ? "" : newBody);
    }
}
