import model.Article;
import service.ArticleService;
import service.SubscriptionService;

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
                    System.out.println("已退出。");
                    running = false;
                    break;
                default:
                    System.out.println("输入无效，请重新选择。");
                    break;
            }

            System.out.println();
        }

        scanner.close();
    }

    private static void printMenu() {
        System.out.println("========== 二师资讯雷达 ==========");
        System.out.println("1. 立即爬取最新资讯");
        System.out.println("2. 关键词搜索");
        System.out.println("3. 管理我的订阅关键词");
        System.out.println("4. 查看统计报告");
        System.out.println("5. 浏览历史归档");
        System.out.println("0. 退出");
        System.out.println("================================");
        System.out.print("请选择：");
    }

    private static void crawlLatestArticles() {
        System.out.println("程序爬取官网资讯");

        ArticleService articleService = new ArticleService();
        ArticleService.CrawlResult result = articleService.crawlAndSaveArticles();

        System.out.println("上次爬取时间：" + result.getLastCrawlTime());
        System.out.println("本次爬取 " + result.getTotalCount() + " 条");
        System.out.println("新增 " + result.getNewCount() + " 条");

        checkSubscriptionMatches(result.getNewArticles());

        if (result.getNewArticles().isEmpty()) {
            System.out.println("暂无新增文章");
            return;
        }

        System.out.println("新增文章列表：");
        for (Article article : result.getNewArticles()) {
            System.out.println("标题：" + article.getTitle());
            System.out.println("日期：" + article.getPublishDate());
            System.out.println("链接：" + article.getUrl());
            System.out.println();
        }
    }

    private static void searchArticles(Scanner scanner) {
        System.out.print("请输入搜索关键词：");
        String keyword = scanner.nextLine().trim();

        if (keyword.isEmpty()) {
            System.out.println("关键词不能为空，请重新输入。");
            return;
        }

        ArticleService articleService = new ArticleService();
        ArticleService.SearchResult result = articleService.searchArticlesByKeyword(keyword);

        if (result.getTotalCount() == 0) {
            System.out.println("暂无历史文章，请先选择菜单 1 爬取最新资讯。");
            return;
        }

        if (result.getMatchedArticles().isEmpty()) {
            System.out.println("没有找到包含“" + keyword + "”的文章，请尝试更换关键词。");
            return;
        }

        System.out.println("共找到 " + result.getMatchedArticles().size() + " 篇相关文章：");
        for (Article article : result.getMatchedArticles()) {
            System.out.println("标题：" + article.getTitle());
            System.out.println("日期：" + article.getPublishDate());
            System.out.println("来源：" + article.getSource());
            System.out.println("链接：" + article.getUrl());
            System.out.println();
        }
    }

    private static void showStatisticsReport() {
        ArticleService articleService = new ArticleService();
        ArticleService.StatisticsReport report = articleService.generateStatisticsReport();

        System.out.println("========== 统计报告 ==========");

        if (report.getTotalCount() == 0) {
            System.out.println("暂无历史文章，请先选择菜单 1 爬取最新资讯。");
            return;
        }

        System.out.println("历史文章总数：" + report.getTotalCount() + " 篇");
        System.out.println("上次爬取时间：" + report.getLastCrawlTime());
        System.out.println();

        System.out.println("一、各栏目文章数量");
        printSourceCounts(report.getSourceCounts());
        System.out.println();

        System.out.println("二、订阅关键词命中频次");
        printKeywordHitCounts(report.getKeywordHitCounts());
        System.out.println();

        System.out.println("三、最近发布的 5 篇文章");
        printRecentArticles(report.getRecentArticles());
    }

    private static void browseArchive(Scanner scanner) {
        ArticleService articleService = new ArticleService();
        int pageNumber = 1;
        int pageSize = 10;
        boolean browsing = true;

        while (browsing) {
            ArticleService.ArchivePageResult result = articleService.getArchivePage(pageNumber, pageSize);

            if (result.getTotalCount() == 0) {
                System.out.println("暂无历史文章，请先选择菜单 1 爬取最新资讯。");
                return;
            }

            printArchivePage(result, pageSize);
            System.out.print("请输入分页命令（n 下一页，p 上一页，q 返回主菜单）：");
            String command = scanner.nextLine().trim().toLowerCase();

            switch (command) {
                case "n":
                    if (result.hasNextPage()) {
                        pageNumber++;
                    } else {
                        System.out.println("已经是最后一页。");
                    }
                    break;
                case "p":
                    if (result.hasPreviousPage()) {
                        pageNumber--;
                    } else {
                        System.out.println("已经是第一页。");
                    }
                    break;
                case "q":
                    browsing = false;
                    break;
                default:
                    System.out.println("输入无效，请输入 n、p 或 q。");
                    break;
            }

            if (browsing) {
                System.out.println();
            }
        }
    }

    private static void printArchivePage(ArticleService.ArchivePageResult result, int pageSize) {
        System.out.println("========== 历史归档 ==========");
        System.out.println("共 " + result.getTotalCount() + " 篇文章，当前第 "
                + result.getCurrentPage() + " / " + result.getTotalPages() + " 页");
        System.out.println();

        List<Article> articles = result.getArticles();
        for (int i = 0; i < articles.size(); i++) {
            Article article = articles.get(i);
            int articleNumber = (result.getCurrentPage() - 1) * pageSize + i + 1;

            System.out.println(articleNumber + ". " + getDisplayText(article.getTitle(), "未填写标题"));
            System.out.println("   日期：" + getDisplayText(article.getPublishDate(), "未填写日期"));
            System.out.println("   来源：" + getDisplayText(article.getSource(), "未知栏目"));
            System.out.println("   链接：" + getDisplayText(article.getUrl(), "未填写链接"));

            String summary = getDisplayText(article.getSummary(), "");
            if (!summary.isEmpty()) {
                System.out.println("   摘要：" + summary);
            }

            System.out.println();
        }
    }

    private static void printSourceCounts(Map<String, Long> sourceCounts) {
        if (sourceCounts.isEmpty()) {
            System.out.println("暂无可统计的栏目数据。");
            return;
        }

        for (Map.Entry<String, Long> entry : sourceCounts.entrySet()) {
            System.out.println("- " + entry.getKey() + "：" + entry.getValue() + " 篇");
        }
    }

    private static void printKeywordHitCounts(Map<String, Long> keywordHitCounts) {
        if (keywordHitCounts.isEmpty()) {
            System.out.println("当前还没有订阅关键词，可在菜单 3 中添加。");
            return;
        }

        for (Map.Entry<String, Long> entry : keywordHitCounts.entrySet()) {
            if (entry.getValue() == 0) {
                System.out.println("- " + entry.getKey() + "：暂无命中");
            } else {
                System.out.println("- " + entry.getKey() + "：" + entry.getValue() + " 次");
            }
        }
    }

    private static void printRecentArticles(List<Article> recentArticles) {
        if (recentArticles.isEmpty()) {
            System.out.println("暂无可展示的最近文章。");
            return;
        }

        for (int i = 0; i < recentArticles.size(); i++) {
            Article article = recentArticles.get(i);

            System.out.println((i + 1) + ". " + getDisplayText(article.getTitle(), "未填写标题"));
            System.out.println("   日期：" + getDisplayText(article.getPublishDate(), "未填写日期"));
            System.out.println("   来源：" + getDisplayText(article.getSource(), "未知栏目"));
            System.out.println("   链接：" + getDisplayText(article.getUrl(), "未填写链接"));
        }
    }

    private static String getDisplayText(String text, String defaultText) {
        if (text == null || text.trim().isEmpty()) {
            return defaultText;
        }

        return text.trim();
    }

    private static void checkSubscriptionMatches(List<Article> newArticles) {
        SubscriptionService subscriptionService = new SubscriptionService();
        List<String> keywords = subscriptionService.getAllKeywords();

        System.out.println();
        System.out.println("订阅关键词校对：");

        if (keywords.isEmpty()) {
            System.out.println("当前还没有订阅关键词，可在菜单 3 中添加。");
            return;
        }

        if (newArticles.isEmpty()) {
            System.out.println("本次没有新增文章，所以没有新的订阅命中。");
            return;
        }

        List<Article> matchedArticles = subscriptionService.findMatchedArticles(newArticles);
        if (matchedArticles.isEmpty()) {
            System.out.println("本次新增文章暂未命中你的订阅关键词。");
            return;
        }

        System.out.println("以下新增文章命中你的订阅关键词：");
        for (Article article : matchedArticles) {
            List<String> matchedKeywords = subscriptionService.findMatchedKeywords(article);

            System.out.println("命中关键词：" + String.join("、", matchedKeywords));
            System.out.println("标题：" + article.getTitle());
            System.out.println("日期：" + article.getPublishDate());
            System.out.println("链接：" + article.getUrl());
            System.out.println();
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
                    System.out.println("输入无效，请重新选择。");
                    break;
            }

            if (managing) {
                System.out.println();
            }
        }
    }

    private static void printSubscriptionMenu() {
        System.out.println("========== 管理我的订阅关键词 ==========");
        System.out.println("1. 查看订阅关键词");
        System.out.println("2. 添加订阅关键词");
        System.out.println("3. 删除订阅关键词");
        System.out.println("0. 返回主菜单");
        System.out.println("====================================");
        System.out.print("请选择：");
    }

    private static void showSubscriptionKeywords(SubscriptionService subscriptionService) {
        List<String> keywords = subscriptionService.getAllKeywords();

        if (keywords.isEmpty()) {
            System.out.println("当前还没有订阅关键词。");
            return;
        }

        System.out.println("当前订阅关键词：");
        for (String keyword : keywords) {
            System.out.println("- " + keyword);
        }
    }

    private static void addSubscriptionKeyword(Scanner scanner, SubscriptionService subscriptionService) {
        System.out.print("请输入要添加的订阅关键词：");
        String keyword = scanner.nextLine().trim();

        if (keyword.isEmpty()) {
            System.out.println("关键词不能为空，添加失败。");
            return;
        }

        if (subscriptionService.addKeyword(keyword)) {
            System.out.println("已添加订阅关键词：“" + keyword + "”。");
        } else {
            System.out.println("订阅关键词“" + keyword + "”已存在，不需要重复添加。");
        }
    }

    private static void deleteSubscriptionKeyword(Scanner scanner, SubscriptionService subscriptionService) {
        System.out.print("请输入要删除的订阅关键词：");
        String keyword = scanner.nextLine().trim();

        if (keyword.isEmpty()) {
            System.out.println("关键词不能为空，删除失败。");
            return;
        }

        if (subscriptionService.deleteKeyword(keyword)) {
            System.out.println("已删除订阅关键词：“" + keyword + "”。");
        } else {
            System.out.println("没有找到订阅关键词“" + keyword + "”，删除失败。");
        }
    }
}
