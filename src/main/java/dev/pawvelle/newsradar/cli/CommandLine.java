package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.Messages;
import dev.pawvelle.newsradar.config.ConfigException;
import dev.pawvelle.newsradar.config.SourceDefinition;
import dev.pawvelle.newsradar.domain.Article;
import dev.pawvelle.newsradar.domain.CrawlReport;
import dev.pawvelle.newsradar.domain.SortKey;
import dev.pawvelle.newsradar.service.Radar;
import dev.pawvelle.newsradar.service.RadarService;

import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;

public final class CommandLine {
    public int execute(String[] args, InputStream in, PrintStream out, PrintStream err) {
        Arguments options;
        try {
            options = Arguments.parse(args == null ? new String[0] : args);
        } catch (UsageException ex) {
            Console console = new Console(out, err, false);
            console.error(ex.getMessage());
            console.help();
            return 2;
        }
        boolean tty = out == System.out && System.console() != null;
        boolean color = tty && !options.noColor() && System.getenv("NO_COLOR") == null;
        Console console = new Console(out, err, color, tty);
        if (options.help() || "help".equals(options.command())) {
            console.help();
            return 0;
        }
        try (Radar radar = RadarService.open(options.config(), options.database())) {
            if (options.command() == null) {
                LineReader fallback = new LineReader(new Scanner(in, StandardCharsets.UTF_8));
                EditingLineReader editing = tty ? EditingLineReader.tryOpen(radar) : null;
                LineSource source = editing == null ? fallback : editing;
                try {
                    new InteractiveShell(radar, source, console).run();
                } finally {
                    if (editing != null) {
                        editing.close();
                    }
                }
                return 0;
            }
            return dispatch(options, radar, console);
        } catch (UsageException ex) {
            console.error(ex.getMessage());
            return 2;
        } catch (ConfigException ex) {
            console.error(Messages.of(ex));
            return 1;
        } catch (RuntimeException ex) {
            console.error(Messages.of(ex));
            if (System.getenv("NEWS_RADAR_DEBUG") != null) {
                ex.printStackTrace(err);
            }
            return 1;
        }
    }

    private static int dispatch(Arguments options, Radar radar, Console console) {
        return switch (options.command()) {
            case "crawl" -> crawl(options, radar, console);
            case "list" -> list(options, radar, console);
            case "search" -> search(options, radar, console);
            case "show" -> show(options, radar, console);
            case "sources" -> sources(options, radar, console);
            case "subscriptions" -> subscriptions(options, radar, console);
            case "stats" -> {
                expectNoPositionals(options);
                console.stats(radar.stats());
                yield 0;
            }
            case "export" -> export(options, radar, console);
            default -> throw new UsageException("未知命令：" + options.command());
        };
    }

    private static int crawl(Arguments options, Radar radar, Console console) {
        expectNoPositionals(options);
        String sourceId = options.flags().get("source");
        int count = sourceId == null
                ? (int) radar.sources().stream().filter(SourceDefinition::enabled).count()
                : 1;
        CrawlReport[] report = new CrawlReport[1];
        console.spin("正在扫描 " + count + " 个资讯源", () -> report[0] = radar.crawl(sourceId));
        console.crawl(report[0], radar.matches(report[0].newArticles()));
        return report[0].hasFailure() ? 1 : 0;
    }

    private static int list(Arguments options, Radar radar, Console console) {
        expectNoPositionals(options);
        int page = positive(options.flags().getOrDefault("page", "1"), "page");
        int size = positive(options.flags().getOrDefault("size", "20"), "size");
        console.articles(radar.list(options.flags().get("source"), page, size));
        return 0;
    }

    private static int search(Arguments options, Radar radar, Console console) {
        if (options.positionals().isEmpty()) {
            throw new UsageException("请提供搜索关键词。");
        }
        String query = String.join(" ", options.positionals());
        SortKey sort = sortOf(options.flags().get("sort"));
        int limit = positive(options.flags().getOrDefault("limit", "50"), "limit");
        var hits = radar.search(query, sort, limit);
        console.search(hits, hits.size(), 1, hits.isEmpty() ? 0 : 1, dev.pawvelle.newsradar.util.Keywords.split(query));
        return 0;
    }

    private static int show(Arguments options, Radar radar, Console console) {
        if (options.positionals().size() != 1) {
            throw new UsageException("用法：show <编号>");
        }
        long id = id(options.positionals().get(0));
        Optional<Article> article = radar.find(id);
        if (article.isEmpty()) {
            console.error("未找到编号 " + id + " 的文章。");
            return 1;
        }
        console.article(article.get(), List.of());
        return 0;
    }

    private static int sources(Arguments options, Radar radar, Console console) {
        List<String> args = options.positionals();
        if (args.isEmpty()) {
            console.sources(radar.sources());
            return 0;
        }
        String action = args.get(0);
        return switch (action) {
            case "enable", "disable" -> {
                if (args.size() != 2) {
                    throw new UsageException("用法：sources " + action + " <标识>");
                }
                radar.setSourceEnabled(args.get(1), "enable".equals(action));
                console.info(("enable".equals(action) ? "已启用 " : "已停用 ") + args.get(1));
                yield 0;
            }
            case "add" -> {
                if (args.size() != 1) {
                    throw new UsageException("sources add 通过选项传入字段。");
                }
                SourceDefinition source = SourceSpecs.fromFlags(options.flags());
                radar.addSource(source);
                console.info("已添加 " + source.id());
                yield 0;
            }
            default -> throw new UsageException("未知的资讯源操作：" + action);
        };
    }

    private static int subscriptions(Arguments options, Radar radar, Console console) {
        List<String> args = options.positionals();
        if (args.isEmpty()) {
            console.subscriptions(radar.subscriptions());
            return 0;
        }
        String action = args.get(0);
        if (!"add".equals(action) && !"remove".equals(action)) {
            throw new UsageException("未知的订阅操作：" + action);
        }
        if (args.size() < 2) {
            throw new UsageException("请提供关键词。");
        }
        String keyword = String.join(" ", args.subList(1, args.size()));
        boolean ok = "add".equals(action) ? radar.addSubscription(keyword) : radar.removeSubscription(keyword);
        if (!ok) {
            console.error("add".equals(action) ? "关键词为空或已存在。" : "没有这个关键词。");
            return 1;
        }
        console.info(("add".equals(action) ? "已添加 " : "已删除 ") + keyword);
        return 0;
    }

    private static int export(Arguments options, Radar radar, Console console) {
        expectNoPositionals(options);
        String format = options.flags().getOrDefault("format", "md");
        String out = options.flags().get("out");
        Path written = radar.export(format, out == null ? null : Path.of(out));
        console.exported(format, written.toString(), radar.list(null, 1, 1).total());
        return 0;
    }

    private static void expectNoPositionals(Arguments options) {
        if (!options.positionals().isEmpty()) {
            throw new UsageException("这个命令不接受多余参数。");
        }
    }

    private static int positive(String raw, String name) {
        try {
            int value = Integer.parseInt(raw);
            if (value < 1) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException ex) {
            throw new UsageException(name + " 需要正整数。");
        }
    }

    private static long id(String raw) {
        try {
            long value = Long.parseLong(raw);
            if (value < 1) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException ex) {
            throw new UsageException("编号需要正整数。");
        }
    }

    private static SortKey sortOf(String raw) {
        if (raw == null || raw.isBlank() || raw.equalsIgnoreCase("relevance") || raw.equalsIgnoreCase("score")) {
            return SortKey.RELEVANCE;
        }
        if (raw.equalsIgnoreCase("date") || raw.equalsIgnoreCase("time")) {
            return SortKey.DATE;
        }
        throw new UsageException("排序只支持 relevance 或 date。");
    }

}
