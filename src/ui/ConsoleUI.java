package ui;

import model.Article;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 控制台展示层，集中负责 Pixel Radar CLI 的所有输出样式。
 */
public final class ConsoleUI {
    private static final int PANEL_WIDTH = 58;

    private ConsoleUI() {
    }

    /**
     * 打印主界面标题。
     */
    public static void printHeader() {
        printPlainTop();
        printBoxLine("二师资讯雷达");
        printBoxLine("Pixel Radar CLI");
        printBoxLine("通知公告 / 学校要闻 / 本地归档");
        printPlainBottom();
    }

    /**
     * 打印在线状态的小型像素猫。
     */
    public static void printPixelCatOnline() {
        System.out.println(TerminalStyle.muted("  /\\_/\\"));
        System.out.println(TerminalStyle.muted(" ( o.o )  ") + TerminalStyle.info("像素猫已上线"));
        System.out.println(TerminalStyle.muted("  > ^ <"));
    }

    /**
     * 打印主菜单和主提示符。
     */
    public static void printMainMenu() {
        printHeader();
        System.out.println();
        printPixelCatOnline();
        System.out.println();
        System.out.println("  [1]  立即爬取最新资讯");
        System.out.println("  [2]  关键词搜索");
        System.out.println("  [3]  管理订阅关键词");
        System.out.println("  [4]  查看统计报告");
        System.out.println("  [5]  浏览历史归档");
        System.out.println("  [0]  退出");
        System.out.println();
        System.out.print(TerminalStyle.highlight("radar > "));
    }

    /**
     * 打印资讯扫描开始提示。
     */
    public static void printScanStart() {
        System.out.println("[SCAN] " + TerminalStyle.info("Radar engine started."));
        System.out.println("[SCAN] " + TerminalStyle.info("正在抓取校园资讯频道..."));
        System.out.println("[SCAN] " + TerminalStyle.info("正在比对本地历史归档..."));
        System.out.println();
        System.out.println(TerminalStyle.muted("  /\\_/\\"));
        System.out.println(TerminalStyle.muted(" ( -.- )  正在监听新信号..."));
        System.out.println(TerminalStyle.muted("  > ^ <"));
        System.out.println();
    }

    /**
     * 打印资讯扫描摘要面板。
     */
    public static void printScanSummary(int fetchedCount, int newCount, int hitCount, int archiveTotal) {
        System.out.println("[OK]   " + TerminalStyle.success("Scan completed."));
        System.out.println();
        printTitledTop("Radar Summary");
        printBoxLine("本次抓取       : " + fetchedCount);
        printBoxLine("新增文章       : " + newCount);
        printBoxLine("关键词命中     : " + hitCount);
        printBoxLine("归档总数       : " + archiveTotal);
        printPlainBottom();
    }

    /**
     * 打印单篇文章卡片。
     */
    public static void printArticleCard(Article article, int index, String tag) {
        printArticleCard(article, index, tag, "", "");
    }

    /**
     * 打印带附加信息的文章卡片，例如 HIT 关键词。
     */
    public static void printArticleCard(Article article, int index, String tag, String detailLabel, String detailValue) {
        String normalizedTag = normalizeTag(tag);
        printArticleTop(normalizedTag + " #" + formatIndex(index), normalizedTag);

        if (article == null) {
            printBoxLine("未填写标题");
            printPlainBottom();
            return;
        }

        printBoxLine(getDisplayText(article.getTitle(), "未填写标题"));
        printBoxLine(getDisplayText(article.getSource(), "未知栏目")
                + " · " + getDisplayText(article.getPublishDate(), "未填写日期"));

        String label = getDisplayText(detailLabel, "");
        String value = getDisplayText(detailValue, "");
        if (!label.isEmpty() && !value.isEmpty()) {
            printBoxLine(label + " : " + value);
        }

        printBoxLine("链接 : " + getDisplayText(article.getUrl(), "未填写链接"));

        String summary = getDisplayText(article.getSummary(), "");
        if (!summary.isEmpty()) {
            printBoxLine("摘要 : " + summary);
        }

        printPlainBottom();
    }

    /**
     * 打印文章列表。
     */
    public static void printArticleList(List<Article> articles, String tag) {
        String normalizedTag = normalizeTag(tag);

        if (articles == null || articles.isEmpty()) {
            printWarn("暂无 " + normalizedTag + " 文章。");
            return;
        }

        for (int i = 0; i < articles.size(); i++) {
            printArticleCard(articles.get(i), i + 1, normalizedTag);
        }
    }

    /**
     * 打印搜索输入提示符。
     */
    public static void printSearchPrompt() {
        printTitledTop("关键词搜索");
        printBoxLine("输入你想查找的校园资讯关键词");
        printBoxLine("检索范围       : 标题 / 摘要 / 来源栏目");
        printBoxLine("推荐关键词     : 奖学金、放假、考试、招聘、讲座");
        printPlainBottom();
        System.out.print(TerminalStyle.highlight("radar/search > "));
    }

    /**
     * 打印搜索摘要面板。
     */
    public static void printSearchSummary(String keyword, int matchedCount, int archiveTotal) {
        printTitledTop("Search Report");
        printBoxLine("关键词         : " + getDisplayText(keyword, "未填写关键词"));
        printBoxLine("匹配结果       : " + matchedCount + " / " + archiveTotal);
        printBoxLine("命中率         : " + formatPercent(matchedCount, archiveTotal));
        printPlainBottom();
    }

    /**
     * 打印关键词搜索的空归档状态。
     */
    public static void printSearchArchiveEmptyState() {
        printTitledTop("历史归档为空");
        printBoxLine("还没有可供搜索的历史文章");
        printBoxLine("建议操作       : 先选择菜单 1 爬取最新资讯");
        printPlainBottom();
    }

    /**
     * 打印关键词搜索无匹配状态。
     */
    public static void printSearchEmptyState(String keyword) {
        printTitledTop("未找到匹配结果");
        printBoxLine("没有找到包含“" + getDisplayText(keyword, "未填写关键词") + "”的历史文章");
        printBoxLine("可以尝试       : 换一个短词 / 先爬取最新资讯 / 查看归档");
        printPlainBottom();
    }

    /**
     * 打印关键词搜索结果列表。
     */
    public static void printSearchResultList(List<Article> articles, String keyword) {
        printSearchResultList(articles, keyword, 1);
    }

    /**
     * 打印带起始序号的关键词搜索结果列表。
     */
    public static void printSearchResultList(List<Article> articles, String keyword, int startIndex) {
        if (articles == null || articles.isEmpty()) {
            printSearchEmptyState(keyword);
            return;
        }

        int safeStartIndex = Math.max(1, startIndex);
        for (int i = 0; i < articles.size(); i++) {
            printSearchResultCard(articles.get(i), safeStartIndex + i, keyword);
        }
    }

    /**
     * 打印关键词搜索专用文章卡片。
     */
    public static void printSearchResultCard(Article article, int index, String keyword) {
        printArticleTop("MATCH #" + formatIndex(index), "MATCH");

        if (article == null) {
            printBoxLine("未填写标题");
            printPlainBottom();
            return;
        }

        printBoxLine(getDisplayText(article.getTitle(), "未填写标题"));
        printBoxLine(getDisplayText(article.getSource(), "未知栏目")
                + " · " + getDisplayText(article.getPublishDate(), "未填写日期"));
        printBoxLine("命中位置       : " + findMatchedFields(article, keyword));

        String summary = getDisplayText(article.getSummary(), "");
        if (!summary.isEmpty()) {
            printBoxLine("摘要           : " + summary);
        }

        printBoxLine("链接           : " + getDisplayText(article.getUrl(), "未填写链接"));
        printPlainBottom();
    }

    /**
     * 打印搜索结果分页头部。
     */
    public static void printSearchResultHeader(String keyword, int totalCount, int currentPage, int totalPages) {
        printTitledTop("命中文章");
        printBoxLine("关键词         : " + getDisplayText(keyword, "未填写关键词"));
        printBoxLine("命中总数       : " + totalCount);
        printBoxLine("当前页码       : " + currentPage + " / " + totalPages);
        printPlainBottom();
    }

    /**
     * 打印搜索结果分页提示符。
     */
    public static void printSearchResultPrompt() {
        System.out.println(TerminalStyle.muted("  命令：n 下一页 / p 上一页 / q 返回主菜单"));
        System.out.print(TerminalStyle.highlight("radar/search/result > "));
    }

    /**
     * 打印订阅管理子菜单。
     */
    public static void printSubscriptionMenu() {
        printTitledTop("订阅管理");
        printBoxLine("[1]  查看订阅关键词");
        printBoxLine("[2]  添加订阅关键词");
        printBoxLine("[3]  删除订阅关键词");
        printBoxLine("[0]  返回主菜单");
        printPlainBottom();
        System.out.print(TerminalStyle.highlight("radar/subscription > "));
    }

    /**
     * 打印订阅关键词面板。
     */
    public static void printSubscriptions(List<String> keywords) {
        printTitledTop("订阅关键词");

        if (keywords == null || keywords.isEmpty()) {
            printBoxLine("--  暂无订阅关键词");
        } else {
            for (int i = 0; i < keywords.size(); i++) {
                printBoxLine(formatIndex(i + 1) + "  " + getDisplayText(keywords.get(i), "未命名关键词"));
            }
        }

        printPlainBottom();
    }

    /**
     * 打印关键词输入提示符。
     */
    public static void printKeywordPrompt(String action) {
        System.out.print(TerminalStyle.highlight("keyword/" + getDisplayText(action, "input") + " > "));
    }

    /**
     * 打印历史归档分页头部。
     */
    public static void printArchiveHeader(int totalCount, int currentPage, int totalPages) {
        printTitledTop("历史归档");
        printBoxLine("归档总数       : " + totalCount);
        printBoxLine("当前页码       : " + currentPage + " / " + totalPages);
        printPlainBottom();
    }

    /**
     * 打印历史归档分页提示符。
     */
    public static void printArchivePrompt() {
        System.out.println(TerminalStyle.muted("  命令：n 下一页 / p 上一页 / q 返回主菜单"));
        System.out.print(TerminalStyle.highlight("radar/archive > "));
    }

    /**
     * 打印统计报告面板。
     */
    public static void printStatisticsReport(String report) {
        printTitledTop("Radar Report");

        String content = getDisplayText(report, "暂无统计报告。");
        String[] lines = content.split("\\R", -1);
        for (String line : lines) {
            printBoxLine(line);
        }

        printPlainBottom();
    }

    /**
     * 打印退出提示。
     */
    public static void printExit() {
        printOk("Radar session closed.");
        System.out.println();
        System.out.println(TerminalStyle.muted("  /\\_/\\"));
        System.out.println(TerminalStyle.muted(" ( o.o )  下次扫描见。"));
        System.out.println(TerminalStyle.muted("  > ^ <"));
    }

    /**
     * 打印成功提示。
     */
    public static void printOk(String message) {
        System.out.println("[OK] " + TerminalStyle.success(message));
    }

    /**
     * 打印数据提示。
     */
    public static void printData(String message) {
        System.out.println("[DATA] " + TerminalStyle.info(message));
    }

    /**
     * 打印警告提示。
     */
    public static void printWarn(String message) {
        System.out.println("[WARN] " + TerminalStyle.warning(message));
    }

    /**
     * 打印错误提示。
     */
    public static void printError(String message) {
        System.out.println("[ERR] " + TerminalStyle.error(message));
    }

    private static void printPlainTop() {
        System.out.println(TerminalStyle.muted("╭" + repeat('─', PANEL_WIDTH + 2) + "╮"));
    }

    private static void printPlainBottom() {
        System.out.println(TerminalStyle.muted("╰" + repeat('─', PANEL_WIDTH + 2) + "╯"));
    }

    private static void printTitledTop(String title) {
        String titleText = "─ " + getDisplayText(title, "") + " ";
        int dashCount = Math.max(1, PANEL_WIDTH + 2 - displayWidth(titleText));
        System.out.println(TerminalStyle.muted("╭" + titleText + repeat('─', dashCount) + "╮"));
    }

    private static void printArticleTop(String title, String tag) {
        String titleText = "─ " + getDisplayText(title, "") + " ";
        int dashCount = Math.max(1, PANEL_WIDTH + 2 - displayWidth(titleText));
        String border = "╭" + titleText + repeat('─', dashCount) + "╮";

        if ("HIT".equals(tag)) {
            System.out.println(TerminalStyle.warning(border));
        } else if ("NEW".equals(tag)) {
            System.out.println(TerminalStyle.success(border));
        } else {
            System.out.println(TerminalStyle.info(border));
        }
    }

    private static void printBoxLine(String text) {
        String value = getDisplayText(text, "");
        int width = displayWidth(value);

        if (width <= PANEL_WIDTH) {
            System.out.println(TerminalStyle.muted("│ ") + padDisplayRight(value, PANEL_WIDTH)
                    + TerminalStyle.muted(" │"));
            return;
        }

        for (String line : wrapDisplayText(value, PANEL_WIDTH)) {
            System.out.println(TerminalStyle.muted("│ ") + padDisplayRight(line, PANEL_WIDTH)
                    + TerminalStyle.muted(" │"));
        }
    }

    private static String normalizeTag(String tag) {
        if (tag == null || tag.trim().isEmpty()) {
            return "INFO";
        }

        return tag.trim().toUpperCase();
    }

    private static String formatIndex(int index) {
        if (index < 10) {
            return "0" + index;
        }

        return String.valueOf(index);
    }

    private static String padDisplayRight(String text, int width) {
        String value = getDisplayText(text, "");
        int spaces = Math.max(0, width - displayWidth(value));
        return value + repeat(' ', spaces);
    }

    private static String repeat(char value, int count) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < count; i++) {
            builder.append(value);
        }

        return builder.toString();
    }

    private static String formatPercent(int value, int total) {
        if (total <= 0) {
            return "0.0%";
        }

        double percent = value * 100.0 / total;
        return String.format(Locale.ROOT, "%.1f%%", percent);
    }

    private static String findMatchedFields(Article article, String keyword) {
        String lowerKeyword = getDisplayText(keyword, "").toLowerCase(Locale.ROOT);
        if (article == null || lowerKeyword.isEmpty()) {
            return "未定位";
        }

        List<String> fields = new ArrayList<>();
        if (containsText(article.getTitle(), lowerKeyword)) {
            fields.add("标题");
        }
        if (containsText(article.getSummary(), lowerKeyword)) {
            fields.add("摘要");
        }
        if (containsText(article.getSource(), lowerKeyword)) {
            fields.add("来源栏目");
        }

        if (fields.isEmpty()) {
            return "未定位";
        }

        return String.join(" / ", fields);
    }

    private static boolean containsText(String text, String lowerKeyword) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(lowerKeyword);
    }

    private static List<String> wrapDisplayText(String text, int width) {
        List<String> lines = new ArrayList<>();
        String value = getDisplayText(text, "");
        StringBuilder currentLine = new StringBuilder();
        int currentWidth = 0;

        for (int i = 0; i < value.length(); ) {
            int codePoint = value.codePointAt(i);
            int codePointWidth = isWide(codePoint) ? 2 : 1;

            if (currentWidth > 0 && currentWidth + codePointWidth > width) {
                lines.add(currentLine.toString());
                currentLine.setLength(0);
                currentWidth = 0;
            }

            currentLine.appendCodePoint(codePoint);
            currentWidth += codePointWidth;
            i += Character.charCount(codePoint);
        }

        if (currentLine.length() > 0) {
            lines.add(currentLine.toString());
        }

        return lines;
    }

    private static int displayWidth(String text) {
        String value = getDisplayText(text, "");
        int width = 0;

        for (int i = 0; i < value.length(); ) {
            int codePoint = value.codePointAt(i);
            width += isWide(codePoint) ? 2 : 1;
            i += Character.charCount(codePoint);
        }

        return width;
    }

    private static boolean isWide(int codePoint) {
        return (codePoint >= 0x2E80 && codePoint <= 0x9FFF)
                || (codePoint >= 0xAC00 && codePoint <= 0xD7AF)
                || (codePoint >= 0xF900 && codePoint <= 0xFAFF)
                || (codePoint >= 0xFE10 && codePoint <= 0xFE6F)
                || (codePoint >= 0xFF00 && codePoint <= 0xFFEF);
    }

    private static String getDisplayText(String text, String defaultText) {
        if (text == null || text.trim().isEmpty()) {
            return defaultText;
        }

        return text.trim();
    }
}
