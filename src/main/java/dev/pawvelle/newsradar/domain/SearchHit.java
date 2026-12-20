package dev.pawvelle.newsradar.domain;

import java.util.List;

public record SearchHit(Article article, int score, List<String> matchedKeywords) {
    public SearchHit {
        matchedKeywords = matchedKeywords == null ? List.of() : List.copyOf(matchedKeywords);
    }
}
