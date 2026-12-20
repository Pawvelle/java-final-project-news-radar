package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.config.SourceDefinition;
import dev.pawvelle.newsradar.domain.Article;
import dev.pawvelle.newsradar.domain.ArticlePage;
import dev.pawvelle.newsradar.domain.CrawlReport;
import dev.pawvelle.newsradar.domain.SearchHit;
import dev.pawvelle.newsradar.domain.SourceCrawlResult;
import dev.pawvelle.newsradar.domain.StatsReport;
import dev.pawvelle.newsradar.domain.SubscriptionMatch;
import dev.pawvelle.newsradar.util.DisplayWidth;

import java.io.PrintStream;
import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Console {
    private static final String ACCENT = "\u001B[33m";
    private static final String RESET = "\u001B[0m";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(ZoneId.systemDefault());

    private final PrintStream out;
    private final PrintStream err;
    private final boolean color;

    public Console(PrintStream out, PrintStream err, boolean color) {
        this.out = out;
        this.err = err;
        this.color = color;
    }

    public void help() {
        out.println("""
                资讯雷达

                用法
                  news-radar [选项] [命令]

                选项
                  --config <文件>     资讯源配置，默认 config/sources.json
                  --db <文件>         SQLite 数据库，默认取配置中的路径
                  --no-color          关闭颜色
                  -h, --help          显示帮助

                命令
                  crawl [--source <标识>]
                  list [--source <标识>] [--page <n>] [--size <n>]
                  search <关键词...> [--sort relevance|date] [--limit <n>]
                  show <编号>
                  sources
                  sources enable <标识>
                  sources disable <标识>
                  sources add --type rss|html --id <标识> --name <名称> --url <地址>
                              [--item <选择器>] [--title <选择器>] [--link <选择器>]
                              [--date <选择器>] [--detail <选择器>] [--content <选择器>]
                              [--pagination <模板>] [--max-pages <n>] [--fetch-detail]
                  subscriptions
                  subscriptions add <关键词>
                  subscriptions remove <关键词>
                  stats
                  export [--format md|json] [--out <文件>]

                不带命令时进入交互模式。多个搜索关键词需同时出现。Ctrl+D 退出。
                设置环境变量 NO_COLOR 时不使用颜色。
                """);
    }

    public void banner() {
        out.println("资讯雷达");
        out.println("抓取 RSS 与网页列表，本地归档、检索和订阅。");
        out.println();
    }

    public void mainMenu() {
        out.println("  1  爬取");
        out.println("  2  文章");
        out.println("  3  搜索");
        out.println("  4  订阅");
        out.println("  5  资讯源");
        out.println("  6  统计");
        out.println("  7  导出");
        out.println("  0  退出");
    }

    public void subMenu(String title, String... items) {
        out.println(title);
        for (String item : items) {
            out.println(item);
        }
    }

    public void prompt(String text) {
        out.print(text);
        out.flush();
    }

    public void info(String message) {
        out.println(message);
    }

    public void error(String message) {
        err.println(accent(message));
    }

    public void crawl(CrawlReport report, List<SubscriptionMatch> matches) {
        out.println("新增 " + accentIf(report.newCount() > 0, Integer.toString(report.newCount()))
                + "    耗时 " + duration(report.duration()));
        out.println();
        for (SourceCrawlResult result : report.results()) {
            String name = DisplayWidth.padRight(result.sourceName(), 24);
            if (result.success()) {
                out.println(name + "  抓取 " + result.fetchedCount()
                        + "    新增 " + accentIf(result.newCount() > 0, Integer.toString(result.newCount()))
                        + "    " + duration(result.duration()));
            } else {
                String partial = result.newCount() > 0 ? "    已入库 " + result.newCount() : "";
                out.println(name + "  " + accent("失败") + partial + "    " + result.error());
            }
        }
        out.println();
        if (matches.isEmpty()) {
            out.println("订阅命中  0");
            return;
        }
        out.println(accent("订阅命中  " + matches.size()));
        for (SubscriptionMatch match : matches) {
            out.println(accent("  " + match.article().id()
                    + "  " + String.join("、", match.keywords())
                    + "  " + match.article().title()));
        }
    }

    public void articles(ArticlePage page) {
        if (page.total() == 0) {
            out.println("还没有文章。");
            return;
        }
        out.println(articleTable(page.articles(), List.of()));
        out.println();
        out.println("第 " + page.page() + "/" + page.totalPages() + " 页，共 " + page.total() + " 篇");
    }

    public void search(List<SearchHit> hits, int total, int page, int pages, List<String> keywords) {
        if (total == 0) {
            out.println("没有匹配的文章。");
            return;
        }
        List<Article> articles = new ArrayList<>();
        for (SearchHit hit : hits) {
            articles.add(hit.article());
        }
        out.println("结果  " + total);
        out.println(articleTable(articles, keywords));
        out.println();
        out.println("第 " + page + "/" + pages + " 页");
    }

    public void article(Article article, List<String> keywords) {
        out.println(article.id() + "  " + highlight(article.title(), keywords));
        out.println("日期  " + (article.publishDate() == null ? "" : article.publishDate()));
        out.println("来源  " + article.sourceName());
        out.println("链接  " + article.canonicalUrl());
        out.println();
        out.println("摘要");
        out.println(highlight(article.summary().isBlank() ? "（无）" : article.summary(), keywords));
        out.println();
        out.println("正文");
        out.println(highlight(article.body().isBlank() ? "（无）" : article.body(), keywords));
    }

    public void sources(List<SourceDefinition> sources) {
        if (sources.isEmpty()) {
            out.println("还没有资讯源。");
            return;
        }
        List<String> headers = List.of("标识", "类型", "状态", "名称");
        List<List<String>> rows = new ArrayList<>();
        for (SourceDefinition source : sources) {
            rows.add(List.of(
                    source.id(),
                    source.type().configValue(),
                    source.enabled() ? "启用" : "停用",
                    source.name()
            ));
        }
        out.println(Table.render(headers, rows, new boolean[]{false, false, false, false}, width(), 3));
    }

    public void subscriptions(List<String> keywords) {
        if (keywords.isEmpty()) {
            out.println("还没有订阅关键词。");
            return;
        }
        for (String keyword : keywords) {
            out.println(keyword);
        }
    }

    public void stats(StatsReport report) {
        out.println("文章    " + report.articleCount());
        out.println("资讯源  " + report.sourceCount());
        out.println("订阅    " + report.subscriptionCount());
        if (report.lastCrawl() == null) {
            out.println("最近爬取  还没有");
        } else {
            StatsReport.LastCrawl last = report.lastCrawl();
            String state = last.success() ? "成功" : accent("有失败");
            out.println("最近爬取  " + TIME.format(last.finishedAt()) + "  " + state + "  新增 " + last.newCount());
        }
        out.println();
        out.println("来源");
        if (report.sources().isEmpty()) {
            out.println("  （无）");
        }
        for (StatsReport.SourceCount source : report.sources()) {
            out.println("  " + DisplayWidth.padRight(source.name(), 28) + "  " + source.count());
        }
        out.println();
        out.println("订阅");
        if (report.keywords().isEmpty()) {
            out.println("  （无）");
        }
        for (StatsReport.KeywordCount keyword : report.keywords()) {
            String count = keyword.count() > 0 ? accent(Long.toString(keyword.count())) : "0";
            out.println("  " + DisplayWidth.padRight(keyword.keyword(), 16) + "  " + count);
        }
        out.println();
        out.println("最近文章");
        if (report.recent().isEmpty()) {
            out.println("  （无）");
            return;
        }
        out.println(articleTable(report.recent(), List.of()));
    }

    private String articleTable(List<Article> articles, List<String> keywords) {
        List<String> headers = List.of("编号", "日期", "来源", "标题");
        List<List<String>> rows = new ArrayList<>();
        for (Article article : articles) {
            rows.add(List.of(
                    Long.toString(article.id()),
                    article.publishDate() == null ? "" : article.publishDate().toString(),
                    article.sourceName(),
                    article.title()
            ));
        }
        String open = color ? ACCENT : "";
        String close = color ? RESET : "";
        return Table.render(
                headers,
                rows,
                new boolean[]{true, false, false, false},
                width(),
                3,
                keywords.isEmpty() ? -1 : 3,
                keywords,
                open,
                close
        );
    }

    private String highlight(String text, List<String> keywords) {
        if (!color || keywords == null || keywords.isEmpty()) {
            return text;
        }
        return Highlighter.highlight(text, keywords, ACCENT, RESET);
    }

    private String accent(String text) {
        if (!color) {
            return text;
        }
        return ACCENT + text + RESET;
    }

    private String accentIf(boolean condition, String text) {
        return condition ? accent(text) : text;
    }

    private static String duration(Duration duration) {
        long millis = Math.max(0, duration.toMillis());
        if (millis < 1000) {
            return millis + "ms";
        }
        return String.format(Locale.ROOT, "%.1fs", millis / 1000.0);
    }

    private static int width() {
        String columns = System.getenv("COLUMNS");
        if (columns != null) {
            try {
                int value = Integer.parseInt(columns.trim());
                if (value >= 40 && value <= 240) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                return 96;
            }
        }
        return 96;
    }
}
