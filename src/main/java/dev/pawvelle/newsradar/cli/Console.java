package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.cli.theme.Palette;
import dev.pawvelle.newsradar.cli.widget.Widgets;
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
import java.util.concurrent.atomic.AtomicReference;

public final class Console {
    static final String ACCENT_CODE = Palette.ROSE;
    private static final String BLUSH_CODE = Palette.BLUSH;
    private static final String RESET = Palette.RESET;
    private static final String DIM_CODE = Palette.SLATE;
    private static final String GREEN_CODE = Palette.MINT;
    private static final String RED_CODE = Palette.CORAL;
    private static final String[] STARS = {"·", "✢", "✳", "✶", "✻", "✽", "✻", "✶", "✳", "✢"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(ZoneId.systemDefault());

    private final PrintStream out;
    private final PrintStream err;
    private final boolean color;
    private final boolean tty;
    private String pendingHint = "";

    public Console(PrintStream out, PrintStream err, boolean color) {
        this(out, err, color, false);
    }

    public Console(PrintStream out, PrintStream err, boolean color, boolean tty) {
        this.out = out;
        this.err = err;
        this.color = color;
        this.tty = tty;
    }

    public boolean animated() {
        return tty && color;
    }

    public void help() {
        out.println("""
                News Radar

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

                不带命令时进入交互模式。直接输入关键词即搜索，/help 查看斜杠命令。Ctrl+D 退出。
                设置环境变量 NO_COLOR 时不使用颜色。
                """);
    }

    public void welcome(String version, String config, String database, int enabled, int articles,
                        int subscriptions, String lastCrawl) {
        if (!animated()) {
            for (String line : WelcomeCard.render(
                    WelcomeCard.PIXELS.length - 1,
                    version,
                    config,
                    database,
                    enabled,
                    articles,
                    subscriptions,
                    lastCrawl,
                    color)) {
                out.println(line);
            }
            return;
        }
        out.print("\u001B[?25l");
        try {
            // JLine 把状态条钉在末行时会先换行，真实终端因此上滚一行。
            // 状态条安装和第一条命令各上滚一次，两行空白把卡片顶边留在屏幕里。
            out.println();
            out.println();
            List<String> drawn = List.of();
            int frames = WelcomeCard.INTRO_FRAMES;
            for (int tick = 0; tick < frames; tick++) {
                if (!drawn.isEmpty()) {
                    out.print("\u001B[" + drawn.size() + "A\u001B[1G");
                }
                drawn = WelcomeCard.intro(tick, version, config, database, enabled, articles,
                        subscriptions, lastCrawl, true);
                for (String line : drawn) {
                    out.print("\u001B[2K");
                    out.println(line);
                }
                out.flush();
                if (tick + 1 < frames) {
                    pause(100);
                }
            }
        } finally {
            out.print("\u001B[?25h");
            out.flush();
        }
    }

    public void rule() {
        out.println(dim("─".repeat(ruleWidth())));
    }

    public void inputArea(String hint) {
        pendingHint = hint == null ? "" : hint;
        out.println(dim("─".repeat(ruleWidth())));
        out.println(accent("❯ "));
        out.println(dim(pendingHint));
        if (tty) {
            int up = linesAbovePrompt(pendingHint, width());
            int column = DisplayWidth.width("❯ ") + 1;
            out.print("\u001B[" + up + "A\u001B[" + column + "G");
            out.flush();
        }
    }

    public void finishInput(String typed) {
        if (!tty) {
            return;
        }
        int down = linesBelowStatus(pendingHint, typed == null ? "" : typed, width());
        for (int index = 0; index < down; index++) {
            out.println();
        }
    }

    public void abandonInput() {
        if (!tty) {
            out.println();
            return;
        }
        int down = visualLines(pendingHint, width()) + 1;
        out.print("\u001B[" + down + "B\r");
        out.flush();
    }

    static String slideBar(int frame) {
        int cells = 8;
        char[] bar = new char[cells];
        java.util.Arrays.fill(bar, '░');
        int head = Math.floorMod(frame, cells + 2);
        for (int offset = -1; offset <= 1; offset++) {
            int position = head + offset;
            if (position >= 0 && position < cells) {
                bar[position] = offset == 0 ? '█' : '▓';
            }
        }
        StringBuilder colored = new StringBuilder();
        for (char cell : bar) {
            colored.append(cell == '░' ? BLUSH_CODE : ACCENT_CODE).append(cell);
        }
        return colored + RESET;
    }

    static int linesAbovePrompt(String hint, int termWidth) {
        return 1 + visualLines(hint, termWidth);
    }

    static int linesBelowStatus(String hint, String typed, int termWidth) {
        int promptRows = occupiedRows(DisplayWidth.width("❯ ") + DisplayWidth.width(typed), termWidth);
        int hintRows = visualLines(hint, termWidth);
        return Math.max(0, hintRows + 1 - promptRows);
    }

    private static int visualLines(String text, int termWidth) {
        return occupiedRows(DisplayWidth.width(text), termWidth);
    }

    private int ruleWidth() {
        return Math.max(8, width() - 1);
    }

    private static int occupiedRows(int contentWidth, int termWidth) {
        if (termWidth <= 0 || contentWidth <= 0) {
            return 1;
        }
        return Math.max(1, (contentWidth + termWidth - 1) / termWidth);
    }

    public void slashHelp() {
        List<String> titles = List.of("采集与阅读", "管理与配置", "统计与导出");
        List<List<String>> bodies = List.of(
                List.of(
                        helpRow("/crawl [标识]", "抓取已启用的来源"),
                        helpRow("/list [页]", "按页列出文章"),
                        helpRow("/search 关键词", "多个词同时匹配"),
                        helpRow("/show 编号", "查看正文")
                ),
                List.of(
                        helpRow("/sources", "查看来源"),
                        helpRow("/sources enable", "启用一个来源"),
                        helpRow("/sources disable", "停用一个来源"),
                        helpRow("/sub add 关键词", "添加订阅"),
                        helpRow("/sub remove 关键词", "删除订阅")
                ),
                List.of(
                        helpRow("/stats", "查看统计"),
                        helpRow("/export [md|json]", "导出归档"),
                        helpRow("/clear", "清屏"),
                        helpRow("/exit", "退出")
                )
        );
        int inner = 0;
        for (int index = 0; index < titles.size(); index++) {
            inner = Math.max(inner, Widgets.innerWidth(titles.get(index), bodies.get(index)));
        }
        out.println();
        for (int index = 0; index < titles.size(); index++) {
            for (String line : Widgets.panel(titles.get(index), bodies.get(index), color, inner)) {
                out.println(line);
            }
            out.println();
        }
        out.println(dim("  不带斜杠的文字会直接搜索。输入文章编号可打开正文。"));
        out.println();
    }

    private String helpRow(String command, String description) {
        return accent(DisplayWidth.padRight(command, 22)) + "  " + dim(description);
    }

    public void clearScreen() {
        if (!tty) {
            return;
        }
        out.print("\u001B[H\u001B[2J");
        out.flush();
    }

    public void spin(String label, Runnable task) {
        if (!animated()) {
            task.run();
            return;
        }
        AtomicReference<RuntimeException> failure = new AtomicReference<>();
        Thread worker = Thread.startVirtualThread(() -> {
            try {
                task.run();
            } catch (RuntimeException ex) {
                failure.set(ex);
            }
        });
        long started = System.nanoTime();
        int frame = 0;
        try {
            while (worker.isAlive()) {
                String star = STARS[frame % STARS.length];
                String seconds = String.format(Locale.ROOT, "%.1f", nanosToSeconds(System.nanoTime() - started));
                String text = " " + label + " ";
                String timer = " (" + seconds + "s)";
                out.print("\r\u001B[2K" + accent(star) + (frame % 2 == 0 ? dim(text) : blush(text))
                        + slideBar(frame) + dim(timer));
                out.flush();
                frame++;
                worker.join(90);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            worker.interrupt();
            throw new IllegalStateException("抓取被中断", ex);
        }
        out.print("\r\u001B[2K");
        out.flush();
        if (failure.get() != null) {
            throw failure.get();
        }
    }

    public void prompt(String text) {
        out.print(text);
        out.flush();
    }

    public void info(String message) {
        out.println(message);
    }

    public void success(String message) {
        out.println(green("✓ ") + message);
    }

    public void error(String message) {
        err.println(red("✗ ") + message);
    }

    public void crawl(CrawlReport report, List<SubscriptionMatch> matches) {
        out.println();
        for (SourceCrawlResult result : report.results()) {
            out.println(accent("⏺ ") + "抓取 " + result.sourceName());
            if (result.success()) {
                String added = result.newCount() > 0
                        ? accent(Integer.toString(result.newCount()))
                        : Integer.toString(result.newCount());
                out.println(dim("  ⎿  ") + "抓到 " + result.fetchedCount() + " 篇 · 新增 " + added
                        + " 篇 · " + duration(result.duration()));
            } else {
                String partial = " （已入库 " + result.newCount() + "）";
                out.println(dim("  ⎿  ") + red("✗ ") + result.error() + dim(partial));
            }
        }
        out.println(dim("新增 " + report.newCount() + " · 耗时 " + duration(report.duration())
                + " · 订阅命中 " + matches.size()));
        out.println();
        if (matches.isEmpty()) {
            return;
        }
        out.println(accent("⏺ ") + "订阅命中");
        for (SubscriptionMatch match : matches) {
            out.println(dim("  ⎿  ") + accent(match.article().id() + "  "
                    + String.join("、", match.keywords()) + "  " + match.article().title()));
        }
    }

    public void articles(ArticlePage page) {
        if (page.total() == 0) {
            out.println("还没有文章。");
            return;
        }
        out.println();
        out.println(Widgets.section("资讯归档",
                "共 " + page.total() + " 篇 · 第 " + page.page() + "/" + page.totalPages() + " 页",
                width(), color));
        printTable(articleTable(page.articles(), List.of()));
        out.println();
    }

    public void pagerHints() {
        out.println(dim("[n] 下一页  [p] 上一页  [编号] 阅读  [q] 返回"));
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
        String query = keywords == null || keywords.isEmpty() ? "" : String.join(" ", keywords);
        out.println();
        out.println(Widgets.section("搜索结果 · " + query, "共 " + total + " 篇", width(), color));
        printTable(articleTable(articles, keywords));
        if (pages > 1) {
            out.println();
            out.println(dim("第 " + page + "/" + pages + " 页"));
        }
    }

    public void article(Article article, List<String> keywords) {
        String date = article.publishDate() == null ? "—" : article.publishDate().toString();
        String url = Widgets.hyperlink(article.canonicalUrl(), animated());
        out.println();
        for (String line : Widgets.panel("文章编号 " + article.id(), List.of(
                cream(article.title()),
                accent(article.sourceName()) + dim("  ·  " + date),
                dim(url)
        ), color)) {
            out.println(line);
        }
        out.println();
        callout("摘要", article.summary().isBlank() ? "（无）" : article.summary(), keywords);
        out.println();
        callout("正文", article.body().isBlank() ? "（无）" : article.body(), keywords);
        out.println();
        out.println(dim("输入 /list 返回列表 · 输入编号继续阅读"));
    }

    private void callout(String label, String text, List<String> keywords) {
        out.println(accent("▎ ") + label);
        int columns = Math.max(8, width() - DisplayWidth.width("▎ ") - 1);
        for (String line : DisplayWidth.wrap(text, columns)) {
            out.println(accent("▎ ") + highlight(line, keywords));
        }
    }

    public void sources(List<SourceDefinition> sources) {
        if (sources.isEmpty()) {
            out.println("还没有资讯源。");
            return;
        }
        out.println();
        out.println(Widgets.section("资讯源", "共 " + sources.size() + " 个", width(), color));
        for (SourceDefinition source : sources) {
            String mark = source.enabled() ? green("● 启用") : dim("○ 停用");
            String kind = "html".equals(source.type().configValue())
                    ? blush("HTML")
                    : Palette.lavender("RSS", color);
            out.println("  " + DisplayWidth.padRight(mark, 8) + "  " + DisplayWidth.padRight(kind, 6)
                    + "  " + DisplayWidth.padRight(source.id(), 16) + "  " + source.name());
        }
        out.println();
        out.println(dim("/sources enable 标识    /sources disable 标识    /sources add --type rss --id ..."));
        out.println();
    }

    public void subscriptions(List<String> keywords) {
        out.println();
        out.println(Widgets.section("订阅", keywords == null ? "0" : Integer.toString(keywords.size()), width(), color));
        if (keywords == null || keywords.isEmpty()) {
            out.println(dim("  还没有订阅关键词。"));
        } else {
            for (String keyword : keywords) {
                out.println("  " + accent("● ") + keyword);
            }
        }
        out.println();
        out.println(dim("/sub add 关键词    /sub remove 关键词"));
        out.println();
    }

    public void exported(String format, String path, int count) {
        String badge = "json".equalsIgnoreCase(format) ? blush("JSON") : accent("MD");
        out.println();
        for (String line : Widgets.panel("导出完成", List.of(
                green("✓ ") + "已导出 " + count + " 篇",
                badge + dim("  " + path)
        ), color)) {
            out.println(line);
        }
        out.println();
    }

    public void stats(StatsReport report) {
        String lastText = "还没有";
        if (report.lastCrawl() != null) {
            StatsReport.LastCrawl last = report.lastCrawl();
            lastText = TIME.format(last.finishedAt()) + (last.success() ? "  ✓" : "  ✗");
        }
        out.println();
        for (String line : Widgets.panel("概览", List.of(
                "文章总数  " + report.articleCount()
                        + "    启用来源  " + report.enabledCount()
                        + "    订阅关键词  " + report.subscriptionCount()
                        + "    最近爬取  " + lastText
        ), color)) {
            out.println(line);
        }
        out.println();
        out.println(Widgets.section("来源分布", "", width(), color));
        if (report.sources().isEmpty()) {
            out.println(dim("  （无）"));
        }
        long sourceMax = 0;
        for (StatsReport.SourceCount source : report.sources()) {
            sourceMax = Math.max(sourceMax, source.count());
        }
        for (StatsReport.SourceCount source : report.sources()) {
            out.println("  " + DisplayWidth.padRight(source.name(), 28) + "  " + source.count());
            out.println("  " + meter(source.count(), sourceMax));
        }
        out.println();
        out.println(Widgets.section("订阅命中", "", width(), color));
        if (report.keywords().isEmpty()) {
            out.println(dim("  （无）"));
        }
        long keywordMax = 0;
        for (StatsReport.KeywordCount keyword : report.keywords()) {
            keywordMax = Math.max(keywordMax, keyword.count());
        }
        for (StatsReport.KeywordCount keyword : report.keywords()) {
            String count = keyword.count() > 0 ? accent(Long.toString(keyword.count())) : "0";
            out.println("  " + DisplayWidth.padRight(keyword.keyword(), 16) + "  " + count);
            out.println("  " + meter(keyword.count(), keywordMax));
        }
        out.println();
        out.println(Widgets.section("最近收录", "", width(), color));
        if (report.recent().isEmpty()) {
            out.println(dim("  （无）"));
            out.println();
            return;
        }
        printTable(articleTable(report.recent(), List.of()));
        out.println();
    }

    private void printTable(String table) {
        String[] lines = table.split("\n", -1);
        for (String line : lines) {
            if (line.indexOf('┼') >= 0) {
                out.println(dim(line));
            } else {
                out.println(line);
            }
        }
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
        String open = color ? ACCENT_CODE : "";
        String close = color ? RESET : "";
        String[] paint = color
                ? new String[]{ACCENT_CODE, DIM_CODE, BLUSH_CODE, ""}
                : null;
        return Table.render(
                headers,
                rows,
                new boolean[]{true, false, false, false},
                width(),
                3,
                keywords.isEmpty() ? -1 : 3,
                keywords,
                open,
                close,
                paint
        );
    }

    private String highlight(String text, List<String> keywords) {
        if (!color || keywords == null || keywords.isEmpty()) {
            return text;
        }
        return Highlighter.highlight(text, keywords, ACCENT_CODE, RESET);
    }

    private String meter(long count, long max) {
        return Widgets.meter(count, max, color);
    }

    private String cream(String text) {
        return Palette.cream(text, color);
    }

    public String editorPrompt() {
        return accent("❯ ");
    }

    private String accent(String text) {
        return color ? ACCENT_CODE + text + RESET : text;
    }

    private String blush(String text) {
        return color ? BLUSH_CODE + text + RESET : text;
    }

    private String dim(String text) {
        return color ? DIM_CODE + text + RESET : text;
    }

    private String green(String text) {
        return color ? GREEN_CODE + text + RESET : text;
    }

    private String red(String text) {
        return color ? RED_CODE + text + RESET : text;
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private static double nanosToSeconds(long nanos) {
        return Math.max(0, nanos) / 1_000_000_000.0;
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
