package dev.pawvelle.newsradar.domain;

import java.util.List;

public record SubscriptionMatch(Article article, List<String> keywords) {
    public SubscriptionMatch {
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
    }
}
