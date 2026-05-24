import model.Article;
import service.ArticleService;
import service.SubscriptionService;
import ui.ConsoleUI;

import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        boolean running = true;

        while (running) {
            printMenu();
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    crawlLatestArticles();
                    break;
                case "2":
                    searchArticles(scanner);
                    break;
                case "3":
                    manageSubscriptions(scanner);
                    break;
                case "4":
                    showStatisticsReport();
                    break;
                case "5":
                    browseArchive(scanner);
                    break;
                case "0":
                    ConsoleUI.printExit();
                    running = false;
                    break;
                default:
                    ConsoleUI.printWarn("输入无效，请重新选择。");
                    break;
            }

            System.out.println();
        }

        scanner.close();
    }

    private static void printMenu() {
        ConsoleUI.printMainMenu();
    }

    private static void crawlLatestArticles() {
        ConsoleUI.printScanStart();

        ArticleService articleService = new ArticleService();
        ArticleService.CrawlResult result = articleService.crawlAndSaveArticles();
        SubscriptionService subscriptionService = new SubscriptionService();
        List<Article> hitArticles = subscriptionService.findMatchedArticles(result.getNewArticles());
        int archiveTotal = articleService.getArchivedArticles().size();

        ConsoleUI.printScanSummary(
                result.getTotalCount(),
                result.getNewCount(),
                hitArticles.size(),
                archiveTotal
        );
        ConsoleUI.printData("上次扫描：" + result.getLastCrawlTime());

        checkSubscriptionMatches(subscriptionService, result.getNewArticles(), hitArticles);

        if (result.getNewArticles().isEmpty()) {
            ConsoleUI.printData("暂无新增文章。");
            return;
        }

        System.out.println();
        ConsoleUI.printData("新增文章列表");
        ConsoleUI.printArticleList(result.getNewArticles(), "NEW");
    }

    private static void searchArticles(Scanner scanner) {
        ConsoleUI.printSearchPrompt();
        String keyword = scanner.nextLine().trim();

        if (keyword.isEmpty()) {
            ConsoleUI.printWarn("关键词不能为空，请重新输入。");
            return;
        }

        ArticleService articleService = new ArticleService();
        ArticleService.SearchResult result = articleService.searchArticlesByKeyword(keyword);

        if (result.getTotalCount() == 0) {
            ConsoleUI.printWarn("暂无历史文章，请先选择菜单 1 爬取最新资讯。");
            return;
        }

        ConsoleUI.printSearchSummary(keyword, result.getMatchedArticles().size(), result.getTotalCount());

        if (result.getMatchedArticles().isEmpty()) {
            ConsoleUI.printWarn("没有找到包含“" + keyword + "”的文章，请尝试更换关键词。");
            return;
        }

        ConsoleUI.printArticleList(result.getMatchedArticles(), "MATCH");
    }

    private static void showStatisticsReport() {
        ArticleService articleService = new ArticleService();
        ArticleService.StatisticsReport report = articleService.generateStatisticsReport();

        if (report.getTotalCount() == 0) {
            ConsoleUI.printWarn("暂无历史文章，请先选择菜单 1 爬取最新资讯。");
            return;
        }

        ConsoleUI.printStatisticsReport(buildStatisticsReportText(report));
    }

    private static void browseArchive(Scanner scanner) {
        ArticleService articleService = new ArticleService();
        int pageNumber = 1;
        int pageSize = 10;
        boolean browsing = true;

        while (browsing) {
            ArticleService.ArchivePageResult result = articleService.getArchivePage(pageNumber, pageSize);

            if (result.getTotalCount() == 0) {
                ConsoleUI.printWarn("暂无历史文章，请先选择菜单 1 爬取最新资讯。");
                return;
            }

            printArchivePage(result, pageSize);
            ConsoleUI.printArchivePrompt();
            String command = scanner.nextLine().trim().toLowerCase();

            switch (command) {
                case "n":
                    if (result.hasNextPage()) {
                        pageNumber++;
                    } else {
                        ConsoleUI.printWarn("已经是最后一页。");
                    }
                    break;
                case "p":
                    if (result.hasPreviousPage()) {
                        pageNumber--;
                    } else {
                        ConsoleUI.printWarn("已经是第一页。");
                    }
                    break;
                case "q":
                    browsing = false;
                    break;
                default:
                    ConsoleUI.printWarn("输入无效，请输入 n、p 或 q。");
                    break;
            }

            if (browsing) {
                System.out.println();
            }
        }
    }

    private static void printArchivePage(ArticleService.ArchivePageResult result, int pageSize) {
        ConsoleUI.printArchiveHeader(result.getTotalCount(), result.getCurrentPage(), result.getTotalPages());

        List<Article> articles = result.getArticles();
        for (int i = 0; i < articles.size(); i++) {
            Article article = articles.get(i);
            int articleNumber = (result.getCurrentPage() - 1) * pageSize + i + 1;
            ConsoleUI.printArticleCard(article, articleNumber, "ARCHIVE");
        }
    }

    private static String buildStatisticsReportText(ArticleService.StatisticsReport report) {
        StringBuilder builder = new StringBuilder();

        builder.append("历史文章总数     : ").append(report.getTotalCount()).append(System.lineSeparator());
        builder.append("订阅关键词数     : ").append(report.getKeywordHitCounts().size()).append(System.lineSeparator());
        builder.append("最近扫描时间     : ").append(report.getLastCrawlTime()).append(System.lineSeparator());
        builder.append(System.lineSeparator());

        builder.append("栏目信号").append(System.lineSeparator());
        appendSourceCounts(builder, report.getSourceCounts());
        builder.append(System.lineSeparator());

        builder.append("关键词命中").append(System.lineSeparator());
        appendKeywordHitCounts(builder, report.getKeywordHitCounts());
        builder.append(System.lineSeparator());

        builder.append("最近资讯").append(System.lineSeparator());
        appendRecentArticles(builder, report.getRecentArticles());

        return builder.toString();
    }

    private static void appendSourceCounts(StringBuilder builder, Map<String, Long> sourceCounts) {
        if (sourceCounts.isEmpty()) {
            builder.append("  暂无可统计的栏目数据。").append(System.lineSeparator());
            return;
        }

        long maxCount = findMaxCount(sourceCounts);
        for (Map.Entry<String, Long> entry : sourceCounts.entrySet()) {
            builder.append("  ")
                    .append(getDisplayText(entry.getKey(), "未知栏目"))
                    .append("  ")
                    .append(buildBar(entry.getValue(), maxCount))
                    .append("  ")
                    .append(entry.getValue())
                    .append(System.lineSeparator());
        }
    }

    private static void appendKeywordHitCounts(StringBuilder builder, Map<String, Long> keywordHitCounts) {
        if (keywordHitCounts.isEmpty()) {
            builder.append("  当前还没有订阅关键词，可在菜单 3 中添加。").append(System.lineSeparator());
            return;
        }

        long maxCount = findMaxCount(keywordHitCounts);
        for (Map.Entry<String, Long> entry : keywordHitCounts.entrySet()) {
            builder.append("  ")
                    .append(getDisplayText(entry.getKey(), "未命名关键词"))
                    .append("  ");
            if (entry.getValue() == 0) {
                builder.append("--");
            } else {
                builder.append(buildBar(entry.getValue(), maxCount))
                        .append("  ")
                        .append(entry.getValue());
            }
            builder.append(System.lineSeparator());
        }
    }

    private static void appendRecentArticles(StringBuilder builder, List<Article> recentArticles) {
        if (recentArticles.isEmpty()) {
            builder.append("- 暂无可展示的最近文章。").append(System.lineSeparator());
            return;
        }

        for (int i = 0; i < recentArticles.size(); i++) {
            Article article = recentArticles.get(i);

            builder.append("  ")
                    .append(formatIndex(i + 1))
                    .append("  ")
                    .append(getDisplayText(article.getPublishDate(), "未填写日期"))
                    .append("  ")
                    .append(getDisplayText(article.getSource(), "未知栏目"))
                    .append(System.lineSeparator());
            builder.append("      ")
                    .append(getDisplayText(article.getTitle(), "未填写标题"))
                    .append(System.lineSeparator());
        }
    }

    private static long findMaxCount(Map<String, Long> counts) {
        long maxCount = 0;
        for (Long count : counts.values()) {
            if (count != null && count > maxCount) {
                maxCount = count;
            }
        }

        return maxCount;
    }

    private static String buildBar(long count, long maxCount) {
        if (count <= 0 || maxCount <= 0) {
            return "--";
        }

        int length = Math.max(1, (int) Math.round(count * 14.0 / maxCount));
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < length; i++) {
            builder.append('█');
        }

        return builder.toString();
    }

    private static String formatIndex(int index) {
        if (index < 10) {
            return "0" + index;
        }

        return String.valueOf(index);
    }

    private static String getDisplayText(String text, String defaultText) {
        if (text == null || text.trim().isEmpty()) {
            return defaultText;
        }

        return text.trim();
    }

    private static void checkSubscriptionMatches(SubscriptionService subscriptionService,
                                                 List<Article> newArticles,
                                                 List<Article> matchedArticles) {
        List<String> keywords = subscriptionService.getAllKeywords();

        System.out.println();
        ConsoleUI.printData("订阅关键词校对");

        if (keywords.isEmpty()) {
            ConsoleUI.printData("当前还没有订阅关键词，可在菜单 3 中添加。");
            return;
        }

        if (newArticles.isEmpty()) {
            ConsoleUI.printData("本次没有新增文章，所以没有新的订阅命中。");
            return;
        }

        if (matchedArticles.isEmpty()) {
            ConsoleUI.printData("本次新增文章暂未命中订阅关键词。");
            return;
        }

        ConsoleUI.printData("以下新增文章命中订阅关键词。");
        for (int i = 0; i < matchedArticles.size(); i++) {
            Article article = matchedArticles.get(i);
            List<String> matchedKeywords = subscriptionService.findMatchedKeywords(article);

            ConsoleUI.printArticleCard(article, i + 1, "HIT", "命中词", String.join("、", matchedKeywords));
        }
    }

    private static void manageSubscriptions(Scanner scanner) {
        SubscriptionService subscriptionService = new SubscriptionService();
        boolean managing = true;

        while (managing) {
            printSubscriptionMenu();
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    showSubscriptionKeywords(subscriptionService);
                    break;
                case "2":
                    addSubscriptionKeyword(scanner, subscriptionService);
                    break;
                case "3":
                    deleteSubscriptionKeyword(scanner, subscriptionService);
                    break;
                case "0":
                    managing = false;
                    break;
                default:
                    ConsoleUI.printWarn("输入无效，请重新选择。");
                    break;
            }

            if (managing) {
                System.out.println();
            }
        }
    }

    private static void printSubscriptionMenu() {
        ConsoleUI.printSubscriptionMenu();
    }

    private static void showSubscriptionKeywords(SubscriptionService subscriptionService) {
        List<String> keywords = subscriptionService.getAllKeywords();
        ConsoleUI.printSubscriptions(keywords);
    }

    private static void addSubscriptionKeyword(Scanner scanner, SubscriptionService subscriptionService) {
        ConsoleUI.printKeywordPrompt("add");
        String keyword = scanner.nextLine().trim();

        if (keyword.isEmpty()) {
            ConsoleUI.printWarn("关键词不能为空，添加失败。");
            return;
        }

        if (subscriptionService.addKeyword(keyword)) {
            ConsoleUI.printOk("已添加订阅关键词：“" + keyword + "”。");
        } else {
            ConsoleUI.printWarn("订阅关键词“" + keyword + "”已存在，不需要重复添加。");
        }
    }

    private static void deleteSubscriptionKeyword(Scanner scanner, SubscriptionService subscriptionService) {
        ConsoleUI.printKeywordPrompt("delete");
        String keyword = scanner.nextLine().trim();

        if (keyword.isEmpty()) {
            ConsoleUI.printWarn("关键词不能为空，删除失败。");
            return;
        }

        if (subscriptionService.deleteKeyword(keyword)) {
            ConsoleUI.printOk("已删除订阅关键词：“" + keyword + "”。");
        } else {
            ConsoleUI.printWarn("没有找到订阅关键词“" + keyword + "”，删除失败。");
        }
    }
}
