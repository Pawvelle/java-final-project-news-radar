package dev.pawvelle.newsradar.util;

import dev.pawvelle.newsradar.domain.Article;

import java.util.ArrayList;
import java.util.List;

public final class ArticleMatch {
    private ArticleMatch() {
    }

    public static boolean contains(Article article, String keyword) {
        if (article == null) {
            return false;
        }
        return Text.containsFolded(article.title(), keyword)
                || Text.containsFolded(article.summary(), keyword)
                || Text.containsFolded(article.body(), keyword)
                || Text.containsFolded(article.sourceName(), keyword);
    }

    public static List<String> matched(Article article, List<String> keywords) {
        List<String> hits = new ArrayList<>();
        if (keywords == null) {
            return hits;
        }
        for (String keyword : keywords) {
            if (contains(article, keyword)) {
                hits.add(keyword);
            }
        }
        return List.copyOf(hits);
    }
}
