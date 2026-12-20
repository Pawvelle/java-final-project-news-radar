package dev.pawvelle.newsradar.service;

import dev.pawvelle.newsradar.config.SourceDefinition;
import dev.pawvelle.newsradar.domain.Article;
import dev.pawvelle.newsradar.domain.ArticlePage;
import dev.pawvelle.newsradar.domain.CrawlReport;
import dev.pawvelle.newsradar.domain.SearchHit;
import dev.pawvelle.newsradar.domain.SortKey;
import dev.pawvelle.newsradar.domain.StatsReport;
import dev.pawvelle.newsradar.domain.SubscriptionMatch;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

public interface Radar extends AutoCloseable {
    CrawlReport crawl(String sourceId);

    ArticlePage list(String sourceId, int page, int size);

    List<SearchHit> search(String query, SortKey sort, int limit);

    Optional<Article> find(long id);

    List<SourceDefinition> sources();

    void setSourceEnabled(String id, boolean enabled);

    SourceDefinition addSource(SourceDefinition source);

    List<String> subscriptions();

    boolean addSubscription(String keyword);

    boolean removeSubscription(String keyword);

    List<SubscriptionMatch> matches(List<Article> articles);

    StatsReport stats();

    Path export(String format, Path out);

    Path configPath();

    Path databasePath();

    @Override
    void close();
}
