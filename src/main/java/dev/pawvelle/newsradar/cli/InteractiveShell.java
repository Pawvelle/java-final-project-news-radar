package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.Messages;
import dev.pawvelle.newsradar.config.SourceDefinition;
import dev.pawvelle.newsradar.config.SourceType;
import dev.pawvelle.newsradar.domain.ArticlePage;
import dev.pawvelle.newsradar.domain.SearchHit;
import dev.pawvelle.newsradar.domain.SortKey;
import dev.pawvelle.newsradar.service.Radar;
import dev.pawvelle.newsradar.util.Keywords;

import java.nio.file.Path;
import java.util.List;

public final class InteractiveShell {
    private final Radar radar;
    private final LineReader reader;
    private final Console console;
    private boolean stopped;

    public InteractiveShell(Radar radar, LineReader reader, Console console) {
        this.radar = radar;
        this.reader = reader;
        this.console = console;
    }

    public void run() {
        console.banner();
        while (!stopped) {
            console.mainMenu();
            String choice = read("\n> ");
            if (choice == null) {
                break;
            }
            switch (choice) {
                case "1" -> attempt(this::crawl);
                case "2" -> attempt(() -> browseArticles(null));
                case "3" -> attempt(this::search);
                case "4" -> attempt(this::subscriptions);
                case "5" -> attempt(this::sources);
                case "6" -> attempt(() -> console.stats(radar.stats()));
                case "7" -> attempt(this::export);
                case "0", "q" -> stopped = true;
                case "" -> {
                }
                default -> console.error("没有这个选项。");
            }
            if (!stopped) {
                console.info("");
            }
        }
        console.info("再见。");
    }

    private void crawl() {
        var report = radar.crawl(null);
        console.crawl(report, radar.matches(report.newArticles()));
    }

    private void browseArticles(String sourceId) {
        int page = 1;
        while (!stopped) {
            ArticlePage result = radar.list(sourceId, page, 15);
            console.articles(result);
            if (result.total() == 0) {
                return;
            }
            String command = read("n 下一页，p 上一页，输入编号查看，q 返回\n> ");
            if (command == null || command.equals("q")) {
                return;
            }
            if (command.equals("n")) {
                if (page >= result.totalPages()) {
                    console.info("已经是最后一页。");
                } else {
                    page++;
                }
            } else if (command.equals("p")) {
                if (page <= 1) {
                    console.info("已经是第一页。");
                } else {
                    page--;
                }
            } else if (!openArticle(command, List.of())) {
                console.error("请输入 n、p、q 或文章编号。");
            }
        }
    }

    private void search() {
        String query = read("关键词，多个词需同时出现\n> ");
        if (query == null) {
            return;
        }
        if (query.isBlank()) {
            console.error("请输入关键词。");
            return;
        }
        List<String> keywords = Keywords.split(query);
        List<SearchHit> hits = radar.search(query, SortKey.RELEVANCE, 50);
        if (hits.isEmpty()) {
            console.search(hits, 0, 1, 0, keywords);
            return;
        }
        int page = 1;
        int size = 15;
        int pages = (hits.size() + size - 1) / size;
        while (!stopped) {
            int from = (page - 1) * size;
            int to = Math.min(from + size, hits.size());
            console.search(hits.subList(from, to), hits.size(), page, pages, keywords);
            String command = read("n 下一页，p 上一页，输入编号查看，q 返回\n> ");
            if (command == null || command.equals("q")) {
                return;
            }
            if (command.equals("n")) {
                if (page >= pages) {
                    console.info("已经是最后一页。");
                } else {
                    page++;
                }
            } else if (command.equals("p")) {
                if (page <= 1) {
                    console.info("已经是第一页。");
                } else {
                    page--;
                }
            } else if (!openArticle(command, keywords)) {
                console.error("请输入 n、p、q 或文章编号。");
            }
        }
    }

    private boolean openArticle(String command, List<String> keywords) {
        if (command.isEmpty() || !command.chars().allMatch(Character::isDigit)) {
            return false;
        }
        long id;
        try {
            id = Long.parseLong(command);
        } catch (NumberFormatException ex) {
            console.error("编号无效。");
            return true;
        }
        radar.find(id).ifPresentOrElse(
                article -> console.article(article, keywords),
                () -> console.error("未找到编号 " + id + " 的文章。")
        );
        return true;
    }

    private void subscriptions() {
        while (!stopped) {
            console.subMenu("订阅", "  1  查看", "  2  添加", "  3  删除", "  0  返回");
            String choice = read("> ");
            if (choice == null || choice.equals("0") || choice.equals("q")) {
                return;
            }
            switch (choice) {
                case "1" -> console.subscriptions(radar.subscriptions());
                case "2" -> addSubscription();
                case "3" -> removeSubscription();
                case "" -> {
                }
                default -> console.error("没有这个选项。");
            }
        }
    }

    private void addSubscription() {
        String keyword = read("关键词\n> ");
        if (keyword == null) {
            return;
        }
        if (keyword.isBlank()) {
            console.error("关键词不能为空。");
            return;
        }
        if (radar.addSubscription(keyword)) {
            console.info("已添加 " + keyword);
        } else {
            console.error("关键词为空或已存在。");
        }
    }

    private void removeSubscription() {
        String keyword = read("关键词\n> ");
        if (keyword == null) {
            return;
        }
        if (radar.removeSubscription(keyword)) {
            console.info("已删除 " + keyword);
        } else {
            console.error("没有这个关键词。");
        }
    }

    private void sources() {
        while (!stopped) {
            console.subMenu("资讯源", "  1  查看", "  2  启用", "  3  停用", "  4  添加", "  0  返回");
            String choice = read("> ");
            if (choice == null || choice.equals("0") || choice.equals("q")) {
                return;
            }
            switch (choice) {
                case "1" -> console.sources(radar.sources());
                case "2" -> changeSource(true);
                case "3" -> changeSource(false);
                case "4" -> addSource();
                case "" -> {
                }
                default -> console.error("没有这个选项。");
            }
        }
    }

    private void changeSource(boolean enabled) {
        String id = read("标识\n> ");
        if (id == null) {
            return;
        }
        if (id.isBlank()) {
            console.error("请输入资讯源标识。");
            return;
        }
        radar.setSourceEnabled(id, enabled);
        console.info((enabled ? "已启用 " : "已停用 ") + id);
    }

    private void addSource() {
        String typeText = read("类型 rss 或 html\n> ");
        if (typeText == null) {
            return;
        }
        SourceType type;
        try {
            type = SourceType.parse(typeText);
        } catch (RuntimeException ex) {
            console.error(Messages.of(ex));
            return;
        }
        String id = required("标识\n> ");
        if (id == null) {
            return;
        }
        String name = required("名称\n> ");
        if (name == null) {
            return;
        }
        String url = required("地址\n> ");
        if (url == null) {
            return;
        }
        String item = "";
        String title = "a";
        String link = "a";
        String date = "";
        String detail = "";
        String pagination = "";
        int maxPages = 1;
        boolean fetchDetail = type == SourceType.HTML;
        if (type == SourceType.HTML) {
            item = required("列表项选择器\n> ");
            if (item == null) {
                return;
            }
            title = optional("标题选择器，直接回车为 a\n> ", "a");
            if (title == null) {
                return;
            }
            link = optional("链接选择器，直接回车与标题相同\n> ", title);
            if (link == null) {
                return;
            }
            date = optional("日期选择器，可留空\n> ", "");
            if (date == null) {
                return;
            }
            detail = optional("正文选择器，可留空\n> ", "");
            if (detail == null) {
                return;
            }
            pagination = optional("分页模板，用 {page} 表示页码，可留空\n> ", "");
            if (pagination == null) {
                return;
            }
            String pages = optional("最大页数，直接回车为 1\n> ", "1");
            if (pages == null) {
                return;
            }
            try {
                maxPages = Integer.parseInt(pages);
            } catch (NumberFormatException ex) {
                console.error("最大页数需要整数。");
                return;
            }
        }
        if (stopped) {
            return;
        }
        radar.addSource(new SourceDefinition(
                id, name, type, true, url, pagination, maxPages,
                item, title, link, date, "", detail, fetchDetail
        ));
        console.info("已添加 " + id);
    }

    private void export() {
        String format = optional("格式 md 或 json，直接回车为 md\n> ", "md");
        if (format == null) {
            return;
        }
        String pathText = optional("导出路径，直接回车使用默认路径\n> ", "");
        if (pathText == null) {
            return;
        }
        Path path = pathText.isBlank() ? null : Path.of(pathText);
        Path written = radar.export(format, path);
        console.info("已导出 " + written);
    }

    private String required(String prompt) {
        String value = read(prompt);
        if (value == null) {
            return null;
        }
        if (value.isBlank()) {
            console.error("这项不能为空。");
            return null;
        }
        return value;
    }

    private String optional(String prompt, String fallback) {
        String value = read(prompt);
        if (value == null) {
            return null;
        }
        return value.isBlank() ? fallback : value;
    }

    private String read(String prompt) {
        if (stopped) {
            return null;
        }
        console.prompt(prompt);
        return reader.readLine().map(String::trim).orElseGet(() -> {
            stopped = true;
            console.info("");
            return null;
        });
    }

    private void attempt(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            console.error(Messages.of(ex));
        }
    }
}
