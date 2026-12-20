package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.Messages;
import dev.pawvelle.newsradar.config.SourceDefinition;
import dev.pawvelle.newsradar.domain.CrawlReport;
import dev.pawvelle.newsradar.domain.SearchHit;
import dev.pawvelle.newsradar.domain.SortKey;
import dev.pawvelle.newsradar.service.Radar;
import dev.pawvelle.newsradar.util.Keywords;

import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class InteractiveShell {
    private static final DateTimeFormatter LAST_CRAWL = DateTimeFormatter.ofPattern("MM-dd HH:mm")
            .withZone(ZoneId.systemDefault());

    private final Radar radar;
    private final LineSource reader;
    private final Console console;
    private boolean stopped;
    private List<String> lastKeywords = List.of();

    public InteractiveShell(Radar radar, LineSource reader, Console console) {
        this.radar = radar;
        this.reader = reader;
        this.console = console;
    }

    public void run() {
        int enabled = (int) radar.sources().stream().filter(SourceDefinition::enabled).count();
        var report = radar.stats();
        String lastCrawl = report.lastCrawl() == null
                ? "还没有"
                : LAST_CRAWL.format(report.lastCrawl().finishedAt());
        console.welcome(
                Version.CURRENT,
                radar.configPath().toString(),
                radar.databasePath().toString(),
                enabled,
                report.articleCount(),
                report.subscriptionCount(),
                lastCrawl
        );
        while (!stopped) {
            String line = read();
            if (line == null) {
                break;
            }
            if (line.isBlank()) {
                continue;
            }
            attempt(() -> dispatch(line.trim()));
            if (!stopped) {
                console.info("");
            }
        }
        console.info("再见。");
    }

    private void dispatch(String line) {
        if (line.chars().allMatch(Character::isDigit)) {
            show(Long.parseLong(line), lastKeywords);
            return;
        }
        if (!line.startsWith("/")) {
            search(line);
            return;
        }
        List<String> tokens = tokenize(line.substring(1));
        if (tokens.isEmpty()) {
            console.error("请输入命令。");
            return;
        }
        String command = tokens.get(0).toLowerCase(Locale.ROOT);
        List<String> args = tokens.subList(1, tokens.size());
        switch (command) {
            case "crawl" -> crawl(args);
            case "list" -> list(args);
            case "search" -> search(String.join(" ", args));
            case "show" -> showCommand(args);
            case "sources" -> sources(args);
            case "sub", "subscriptions" -> subscriptions(args);
            case "stats" -> console.stats(radar.stats());
            case "export" -> export(args);
            case "help" -> console.slashHelp();
            case "clear" -> console.clearScreen();
            case "exit", "quit" -> stopped = true;
            default -> console.error("没有这条命令。输入 /help 查看。");
        }
    }

    private void crawl(List<String> args) {
        String sourceId = args.isEmpty() ? null : args.get(0);
        int count = sourceId == null
                ? (int) radar.sources().stream().filter(SourceDefinition::enabled).count()
                : 1;
        CrawlReport[] report = new CrawlReport[1];
        console.spin("正在扫描 " + count + " 个资讯源", () -> report[0] = radar.crawl(sourceId));
        console.crawl(report[0], radar.matches(report[0].newArticles()));
    }

    private void list(List<String> args) {
        int page = 1;
        String sourceId = null;
        for (int index = 0; index < args.size(); index++) {
            String token = args.get(index);
            if ("--source".equals(token) && index + 1 < args.size()) {
                sourceId = args.get(++index);
            } else if (token.chars().allMatch(Character::isDigit)) {
                page = Integer.parseInt(token);
            } else {
                throw new UsageException("用法：/list [页] [--source 标识]");
            }
        }
        browseList(sourceId, page);
    }

    private void browseList(String sourceId, int page) {
        while (!stopped) {
            var result = radar.list(sourceId, page, 15);
            console.articles(result);
            if (result.total() == 0) {
                return;
            }
            console.pagerHints();
            String line = read();
            if (line == null || line.isBlank() || "q".equals(line) || "/q".equals(line)) {
                return;
            }
            if ("n".equals(line) || "/n".equals(line)) {
                if (page < result.totalPages()) {
                    page++;
                }
                continue;
            }
            if ("p".equals(line) || "/p".equals(line)) {
                if (page > 1) {
                    page--;
                }
                continue;
            }
            if (line.chars().allMatch(Character::isDigit)) {
                show(Long.parseLong(line), List.of());
                continue;
            }
            dispatch(line);
            return;
        }
    }

    private void search(String query) {
        if (query == null || query.isBlank()) {
            console.error("请输入关键词。");
            return;
        }
        lastKeywords = Keywords.split(query);
        List<SearchHit> hits = radar.search(query, SortKey.RELEVANCE, 50);
        console.search(hits, hits.size(), 1, hits.isEmpty() ? 0 : 1, lastKeywords);
        if (hits.isEmpty()) {
            return;
        }
        console.pagerHints();
        while (!stopped) {
            String line = read();
            if (line == null || line.isBlank() || "q".equals(line) || "/q".equals(line)) {
                return;
            }
            if ("n".equals(line) || "/n".equals(line) || "p".equals(line) || "/p".equals(line)) {
                continue;
            }
            if (line.chars().allMatch(Character::isDigit)) {
                show(Long.parseLong(line), lastKeywords);
                continue;
            }
            dispatch(line);
            return;
        }
    }

    private void showCommand(List<String> args) {
        if (args.size() != 1 || !args.get(0).chars().allMatch(Character::isDigit)) {
            throw new UsageException("用法：/show 编号");
        }
        show(Long.parseLong(args.get(0)), lastKeywords);
    }

    private void show(long id, List<String> keywords) {
        radar.find(id).ifPresentOrElse(
                article -> console.article(article, keywords),
                () -> console.error("未找到编号 " + id + " 的文章。")
        );
    }

    private void sources(List<String> args) {
        if (args.isEmpty()) {
            console.sources(radar.sources());
            return;
        }
        String action = args.get(0);
        switch (action) {
            case "enable", "disable" -> {
                if (args.size() != 2) {
                    throw new UsageException("用法：/sources " + action + " 标识");
                }
                radar.setSourceEnabled(args.get(1), "enable".equals(action));
                console.success(("enable".equals(action) ? "已启用 " : "已停用 ") + args.get(1));
            }
            case "add" -> {
                radar.addSource(SourceSpecs.fromFlags(flags(args.subList(1, args.size()))));
                console.success("已添加来源。");
            }
            default -> throw new UsageException("用法：/sources [enable|disable|add]");
        }
    }

    private void subscriptions(List<String> args) {
        if (args.isEmpty()) {
            console.subscriptions(radar.subscriptions());
            return;
        }
        String action = args.get(0);
        if (!"add".equals(action) && !"remove".equals(action)) {
            throw new UsageException("用法：/sub add|remove 关键词");
        }
        if (args.size() < 2) {
            throw new UsageException("请提供关键词。");
        }
        String keyword = String.join(" ", args.subList(1, args.size()));
        boolean ok = "add".equals(action) ? radar.addSubscription(keyword) : radar.removeSubscription(keyword);
        if (!ok) {
            console.error("add".equals(action) ? "关键词为空或已存在。" : "没有这个关键词。");
            return;
        }
        console.success(("add".equals(action) ? "已添加 " : "已删除 ") + keyword);
    }

    private void export(List<String> args) {
        String format = "md";
        Path path = null;
        if (!args.isEmpty()) {
            String first = args.get(0);
            if ("md".equalsIgnoreCase(first) || "json".equalsIgnoreCase(first) || "markdown".equalsIgnoreCase(first)) {
                format = first;
                if (args.size() > 1) {
                    path = Path.of(String.join(" ", args.subList(1, args.size())));
                }
            } else {
                path = Path.of(String.join(" ", args));
                if (first.endsWith(".json")) {
                    format = "json";
                }
            }
        }
        Path written = radar.export(format, path);
        console.exported(format, written.toString(), radar.list(null, 1, 1).total());
    }

    private String read() {
        if (stopped) {
            return null;
        }
        String hint = statusText();
        if (reader.editing()) {
            console.rule();
            return reader.readLine(console.editorPrompt(), hint).map(raw -> raw.trim()).orElseGet(() -> {
                stopped = true;
                console.abandonInput();
                return null;
            });
        }
        console.inputArea(hint);
        return reader.readLine().map(raw -> {
            console.finishInput(raw);
            return raw.trim();
        }).orElseGet(() -> {
            stopped = true;
            console.abandonInput();
            return null;
        });
    }

    private String statusText() {
        int enabled = (int) radar.sources().stream().filter(SourceDefinition::enabled).count();
        int articles = radar.list(null, 1, 1).total();
        int subscriptions = radar.subscriptions().size();
        String keys = reader.editing()
                ? "↑↓ 历史 · Tab 补全 · Ctrl+D 退出"
                : "Ctrl+D 退出";
        return "● " + enabled + " 源已启用 · " + articles + " 篇文章 · " + subscriptions
                + " 订阅  │  /help 命令 · " + keys;
    }

    private void attempt(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            console.error(Messages.of(ex));
        }
    }

    static List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int index = 0; index < text.length(); index++) {
            char value = text.charAt(index);
            if (value == '"') {
                quoted = !quoted;
                continue;
            }
            if (!quoted && Character.isWhitespace(value)) {
                if (!current.isEmpty()) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
                continue;
            }
            current.append(value);
        }
        if (!current.isEmpty()) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    private static Map<String, String> flags(List<String> tokens) {
        Map<String, String> values = new LinkedHashMap<>();
        for (int index = 0; index < tokens.size(); index++) {
            String token = tokens.get(index);
            if ("--no-fetch-detail".equals(token)) {
                values.put("fetch-detail", "false");
                continue;
            }
            if ("--fetch-detail".equals(token)) {
                values.put("fetch-detail", "true");
                continue;
            }
            if (!token.startsWith("--") || index + 1 >= tokens.size()) {
                throw new UsageException("来源参数需要成对的选项和值。");
            }
            values.put(token.substring(2), tokens.get(++index));
        }
        return values;
    }
}
