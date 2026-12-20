package dev.pawvelle.newsradar.crawl;

import dev.pawvelle.newsradar.Messages;
import dev.pawvelle.newsradar.config.SourceDefinition;
import dev.pawvelle.newsradar.config.SourceType;
import dev.pawvelle.newsradar.domain.Article;
import dev.pawvelle.newsradar.domain.SourceCrawlResult;
import dev.pawvelle.newsradar.fetch.PageFetcher;
import dev.pawvelle.newsradar.fetch.PoliteFetcher;
import dev.pawvelle.newsradar.parse.FeedParser;
import dev.pawvelle.newsradar.parse.HtmlDetailParser;
import dev.pawvelle.newsradar.parse.HtmlListParser;
import dev.pawvelle.newsradar.parse.ParsedItem;
import dev.pawvelle.newsradar.store.ArticleRepository;
import dev.pawvelle.newsradar.util.Text;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class CrawlService {
    private final PageFetcher fetcher;
    private final ArticleRepository articles;
    private final HtmlListParser htmlListParser;
    private final HtmlDetailParser htmlDetailParser;
    private final FeedParser feedParser;
    private final int concurrency;
    private final long politenessDelayMillis;
    private final Clock clock;

    public CrawlService(PageFetcher fetcher,
                        ArticleRepository articles,
                        HtmlListParser htmlListParser,
                        HtmlDetailParser htmlDetailParser,
                        FeedParser feedParser,
                        int concurrency,
                        long politenessDelayMillis,
                        Clock clock) {
        this.fetcher = fetcher;
        this.articles = articles;
        this.htmlListParser = htmlListParser;
        this.htmlDetailParser = htmlDetailParser;
        this.feedParser = feedParser;
        this.concurrency = Math.max(1, concurrency);
        this.politenessDelayMillis = Math.max(0, politenessDelayMillis);
        this.clock = clock == null ? Clock.systemUTC() : clock;
    }

    public List<SourceCrawlResult> crawl(List<SourceDefinition> sources) {
        if (sources == null || sources.isEmpty()) {
            return List.of();
        }
        PageFetcher http = new PoliteFetcher(fetcher, concurrency, politenessDelayMillis);
        SourceCrawlResult[] results = new SourceCrawlResult[sources.size()];
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> futures = new ArrayList<>();
            for (int index = 0; index < sources.size(); index++) {
                int position = index;
                SourceDefinition source = sources.get(index);
                futures.add(executor.submit(() -> results[position] = crawlOne(http, source)));
            }
            for (Future<?> future : futures) {
                try {
                    future.get();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new CrawlException("爬取被中断");
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    throw new CrawlException(Messages.of(cause));
                }
            }
        }
        List<SourceCrawlResult> ordered = new ArrayList<>();
        for (int index = 0; index < results.length; index++) {
            if (results[index] != null) {
                ordered.add(results[index]);
            } else {
                SourceDefinition source = sources.get(index);
                ordered.add(SourceCrawlResult.failure(
                        source.id(), source.name(), 0, 0, Duration.ZERO, "爬取没有返回结果", List.of()));
            }
        }
        return List.copyOf(ordered);
    }

    private SourceCrawlResult crawlOne(PageFetcher http, SourceDefinition source) {
        long started = System.nanoTime();
        int[] observed = {0};
        List<Article> saved = new ArrayList<>();
        try {
            source.validate();
            List<ParsedItem> fresh = source.type() == SourceType.HTML
                    ? collectHtml(http, source, observed)
                    : collectFeed(http, source, observed);
            for (ParsedItem item : enrich(http, source, fresh)) {
                articles.insertIfAbsent(toArticle(source, item)).ifPresent(saved::add);
            }
            return SourceCrawlResult.success(
                    source.id(), source.name(), observed[0], saved.size(), elapsed(started), saved);
        } catch (Exception ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return SourceCrawlResult.failure(
                    source.id(), source.name(), observed[0], saved.size(), elapsed(started), Messages.of(ex), saved);
        }
    }

    private List<ParsedItem> collectHtml(PageFetcher http, SourceDefinition source, int[] observed) {
        List<ParsedItem> fresh = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int page = 1; page <= source.maxPages(); page++) {
            String pageUrl = source.pageUrl(page);
            String html = http.fetch(pageUrl);
            List<ParsedItem> items = htmlListParser.parse(html, pageUrl, source);
            if (items.isEmpty()) {
                if (page == 1) {
                    throw new CrawlException(source.name() + " 的列表页没有解析到文章，请检查选择器。");
                }
                break;
            }
            int newOnPage = 0;
            for (ParsedItem item : items) {
                observed[0]++;
                if (item.canonicalUrl().isBlank() || !seen.add(item.canonicalUrl())) {
                    continue;
                }
                if (articles.exists(item.canonicalUrl())) {
                    continue;
                }
                newOnPage++;
                fresh.add(item);
            }
            if (newOnPage == 0) {
                break;
            }
        }
        return fresh;
    }

    private List<ParsedItem> collectFeed(PageFetcher http, SourceDefinition source, int[] observed) {
        List<ParsedItem> fresh = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ParsedItem item : feedParser.parse(http.fetch(source.url()))) {
            observed[0]++;
            if (item.canonicalUrl().isBlank() || !seen.add(item.canonicalUrl())) {
                continue;
            }
            if (articles.exists(item.canonicalUrl())) {
                continue;
            }
            fresh.add(item);
        }
        return fresh;
    }

    private List<ParsedItem> enrich(PageFetcher http, SourceDefinition source, List<ParsedItem> fresh) throws Exception {
        if (!source.fetchDetail() || fresh.isEmpty()) {
            return fresh;
        }
        ParsedItem[] enriched = new ParsedItem[fresh.size()];
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> futures = new ArrayList<>();
            for (int index = 0; index < fresh.size(); index++) {
                int position = index;
                ParsedItem item = fresh.get(index);
                futures.add(executor.submit(() -> enriched[position] = fetchDetail(http, source, item)));
            }
            for (Future<?> future : futures) {
                future.get();
            }
        }
        List<ParsedItem> results = new ArrayList<>();
        for (int index = 0; index < enriched.length; index++) {
            results.add(enriched[index] == null ? fresh.get(index) : enriched[index]);
        }
        return results;
    }

    private ParsedItem fetchDetail(PageFetcher http, SourceDefinition source, ParsedItem item) {
        try {
            String body = htmlDetailParser.parseBody(http.fetch(item.fetchUrl()), source.detailContentSelector());
            if (body.isBlank()) {
                return item;
            }
            return item.withBody(body);
        } catch (RuntimeException ex) {
            return item;
        }
    }

    private Article toArticle(SourceDefinition source, ParsedItem item) {
        String body = Text.limit(item.body(), 100_000);
        String basis = body.isBlank() ? item.excerpt() : body;
        return new Article(
                0,
                item.canonicalUrl(),
                Text.clean(item.title()),
                source.id(),
                source.name(),
                item.publishDate(),
                clock.instant(),
                Text.excerpt(basis, 180),
                body
        );
    }

    private static Duration elapsed(long startedNanos) {
        return Duration.ofNanos(Math.max(0, System.nanoTime() - startedNanos));
    }
}
