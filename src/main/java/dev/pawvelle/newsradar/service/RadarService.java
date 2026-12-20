package dev.pawvelle.newsradar.service;

import dev.pawvelle.newsradar.config.ConfigException;
import dev.pawvelle.newsradar.config.ConfigStore;
import dev.pawvelle.newsradar.config.SourceDefinition;
import dev.pawvelle.newsradar.crawl.CrawlService;
import dev.pawvelle.newsradar.domain.Article;
import dev.pawvelle.newsradar.domain.ArticlePage;
import dev.pawvelle.newsradar.domain.CrawlReport;
import dev.pawvelle.newsradar.domain.SearchHit;
import dev.pawvelle.newsradar.domain.SortKey;
import dev.pawvelle.newsradar.domain.SourceCrawlResult;
import dev.pawvelle.newsradar.domain.StatsReport;
import dev.pawvelle.newsradar.domain.SubscriptionMatch;
import dev.pawvelle.newsradar.fetch.JsoupPageFetcher;
import dev.pawvelle.newsradar.parse.FeedParser;
import dev.pawvelle.newsradar.parse.HtmlDetailParser;
import dev.pawvelle.newsradar.parse.HtmlListParser;
import dev.pawvelle.newsradar.store.ArticleRepository;
import dev.pawvelle.newsradar.store.CrawlLogRepository;
import dev.pawvelle.newsradar.store.SqliteDatabase;
import dev.pawvelle.newsradar.store.SubscriptionRepository;
import dev.pawvelle.newsradar.util.ArticleMatch;
import dev.pawvelle.newsradar.util.Keywords;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class RadarService implements Radar {
    private final ConfigStore configStore;
    private final SqliteDatabase database;
    private final ArticleRepository articles;
    private final SubscriptionRepository subscriptions;
    private final CrawlLogRepository logs;
    private final CrawlService crawlService;
    private final ExportService exportService;
    private final Clock clock;
    private final Path databasePath;

    public RadarService(ConfigStore configStore,
                        SqliteDatabase database,
                        ArticleRepository articles,
                        SubscriptionRepository subscriptions,
                        CrawlLogRepository logs,
                        CrawlService crawlService,
                        ExportService exportService,
                        Clock clock,
                        Path databasePath) {
        this.configStore = configStore;
        this.database = database;
        this.articles = articles;
        this.subscriptions = subscriptions;
        this.logs = logs;
        this.crawlService = crawlService;
        this.exportService = exportService;
        this.clock = clock == null ? Clock.systemUTC() : clock;
        this.databasePath = databasePath == null ? Path.of("data", "news-radar.db") : databasePath;
    }

    public static RadarService open(Path configPath, Path databaseOverride) {
        ConfigStore store = ConfigStore.open(configPath);
        Path database = databaseOverride != null ? databaseOverride : Path.of(store.config().database());
        SqliteDatabase sqlite = new SqliteDatabase(database);
        ArticleRepository articleRepository = new ArticleRepository(sqlite);
        CrawlService crawlService = new CrawlService(
                new JsoupPageFetcher(
                        store.config().timeoutMillis(),
                        store.config().retries(),
                        store.config().userAgent()
                ),
                articleRepository,
                new HtmlListParser(),
                new HtmlDetailParser(),
                new FeedParser(),
                store.config().concurrency(),
                store.config().politenessDelayMillis(),
                Clock.systemUTC()
        );
        return new RadarService(
                store,
                sqlite,
                articleRepository,
                new SubscriptionRepository(sqlite),
                new CrawlLogRepository(sqlite),
                crawlService,
                new ExportService(),
                Clock.systemUTC(),
                database
        );
    }

    @Override
    public CrawlReport crawl(String sourceId) {
        List<SourceDefinition> selected;
        if (sourceId == null || sourceId.isBlank()) {
            selected = configStore.config().sources().stream().filter(SourceDefinition::enabled).toList();
            if (selected.isEmpty()) {
                throw new ConfigException("没有启用的资讯源。");
            }
        } else {
            selected = List.of(configStore.config().require(sourceId));
        }
        Instant started = clock.instant();
        List<SourceCrawlResult> results = crawlService.crawl(selected);
        CrawlReport report = new CrawlReport(results, started, clock.instant());
        logs.save(report);
        return report;
    }

    @Override
    public ArticlePage list(String sourceId, int page, int size) {
        int safeSize = Math.min(100, Math.max(1, size));
        int safePage = Math.max(1, page);
        String filter = sourceId == null || sourceId.isBlank() ? null : sourceId;
        int total = articles.count(filter);
        int offset = (safePage - 1) * safeSize;
        List<Article> rows = total == 0 || offset >= total
                ? List.of()
                : articles.page(filter, safeSize, offset);
        return new ArticlePage(rows, safePage, safeSize, total);
    }

    @Override
    public List<SearchHit> search(String query, SortKey sort, int limit) {
        int bounded = Math.min(200, Math.max(1, limit));
        return articles.search(Keywords.split(query), sort == null ? SortKey.RELEVANCE : sort, bounded);
    }

    @Override
    public Optional<Article> find(long id) {
        return articles.find(id);
    }

    @Override
    public List<SourceDefinition> sources() {
        return configStore.config().sources();
    }

    @Override
    public void setSourceEnabled(String id, boolean enabled) {
        configStore.setEnabled(id, enabled);
    }

    @Override
    public SourceDefinition addSource(SourceDefinition source) {
        return configStore.add(source);
    }

    @Override
    public List<String> subscriptions() {
        return subscriptions.list();
    }

    @Override
    public boolean addSubscription(String keyword) {
        return subscriptions.add(keyword);
    }

    @Override
    public boolean removeSubscription(String keyword) {
        return subscriptions.remove(keyword);
    }

    @Override
    public List<SubscriptionMatch> matches(List<Article> incoming) {
        List<String> keywords = subscriptions.list();
        if (keywords.isEmpty() || incoming == null || incoming.isEmpty()) {
            return List.of();
        }
        List<SubscriptionMatch> matches = new ArrayList<>();
        for (Article article : incoming) {
            List<String> hit = ArticleMatch.matched(article, keywords);
            if (!hit.isEmpty()) {
                matches.add(new SubscriptionMatch(article, hit));
            }
        }
        return List.copyOf(matches);
    }

    @Override
    public StatsReport stats() {
        List<SourceDefinition> configured = configStore.config().sources();
        Map<String, StatsReport.SourceCount> counts = articles.countBySource();
        List<StatsReport.SourceCount> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (SourceDefinition source : configured) {
            StatsReport.SourceCount found = counts.get(source.id());
            rows.add(found == null
                    ? new StatsReport.SourceCount(source.id(), source.name(), 0)
                    : found);
            seen.add(source.id());
        }
        for (StatsReport.SourceCount extra : counts.values()) {
            if (!seen.contains(extra.sourceId())) {
                rows.add(extra);
            }
        }
        List<StatsReport.KeywordCount> keywords = new ArrayList<>();
        for (String keyword : subscriptions.list()) {
            keywords.add(new StatsReport.KeywordCount(keyword, articles.countContaining(keyword)));
        }
        int enabled = (int) configured.stream().filter(SourceDefinition::enabled).count();
        return new StatsReport(
                articles.count(null),
                configured.size(),
                enabled,
                keywords.size(),
                logs.latest().orElse(null),
                rows,
                keywords,
                articles.page(null, 5, 0)
        );
    }

    @Override
    public Path export(String format, Path out) {
        String kind = format == null || format.isBlank() ? "md" : format.trim().toLowerCase(Locale.ROOT);
        Path target = out;
        if (target == null) {
            target = Path.of("data", "json".equals(kind) ? "news-radar.json" : "news-radar.md");
        }
        List<Article> all = articles.listAll();
        return switch (kind) {
            case "md", "markdown" -> exportService.markdown(all, target);
            case "json" -> exportService.json(all, target);
            default -> throw new ConfigException("导出格式只支持 md 或 json。");
        };
    }

    @Override
    public Path configPath() {
        Path path = configStore.path();
        return path == null ? Path.of("config", "sources.json") : path;
    }

    @Override
    public Path databasePath() {
        return databasePath;
    }

    @Override
    public void close() {
        database.close();
    }
}
