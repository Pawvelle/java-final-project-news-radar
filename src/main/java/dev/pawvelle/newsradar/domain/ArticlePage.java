package dev.pawvelle.newsradar.domain;

import java.util.List;

public record ArticlePage(List<Article> articles, int page, int size, int total) {
    public ArticlePage {
        articles = articles == null ? List.of() : List.copyOf(articles);
    }

    public int totalPages() {
        if (total <= 0 || size <= 0) {
            return 0;
        }
        return (total + size - 1) / size;
    }
}
