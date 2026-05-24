package app;

import model.Article;
import service.ArticleService;
import service.SubscriptionService;
import ui.ConsoleUI;
import ui.StatisticsReportFormatter;

import java.util.List;
import java.util.Scanner;

/**
 * 文章相关控制台流程：爬取、搜索、统计和归档浏览。
 */
public class ArticleConsoleController {
    private static final int ARCHIVE_PAGE_SIZE = 10;
    private static final int SEARCH_PAGE_SIZE = 5;

    private final ArticleService articleService;
    private final SubscriptionService subscriptionService;

    public ArticleConsoleController(ArticleService articleService, SubscriptionService subscriptionService) {
        this.articleService = articleService;
        this.subscriptionService = subscriptionService;
    }

    public void crawlLatestArticles() {
        ConsoleUI.printScanStart();

        ArticleService.CrawlResult result = articleService.crawlAndSaveArticles();
        List<Article> hitArticles = subscriptionService.findMatchedArticles(result.getNewArticles());
        int archiveTotal = articleService.getArchivedArticles().size();

        ConsoleUI.printScanSummary(
                result.getTotalCount(),
                result.getNewCount(),
                hitArticles.size(),
                archiveTotal
        );
        ConsoleUI.printData("上次扫描：" + result.getLastCrawlTime());

        checkSubscriptionMatches(result.getNewArticles(), hitArticles);

        if (result.getNewArticles().isEmpty()) {
            ConsoleUI.printData("暂无新增文章。");
            return;
        }

        System.out.println();
        ConsoleUI.printData("新增文章列表");
        ConsoleUI.printArticleList(result.getNewArticles(), "NEW");
    }

    public void searchArticles(Scanner scanner) {
        ConsoleUI.printSearchPrompt();
        String keyword = scanner.nextLine().trim();

        if (keyword.isEmpty()) {
            ConsoleUI.printWarn("关键词不能为空，请重新输入。");
            return;
        }

        ArticleService.SearchResult result = articleService.searchArticlesByKeyword(keyword);

        System.out.println();

        if (result.getTotalCount() == 0) {
            ConsoleUI.printSearchArchiveEmptyState();
            return;
        }

        ConsoleUI.printSearchSummary(keyword, result.getMatchedArticles().size(), result.getTotalCount());

        if (result.getMatchedArticles().isEmpty()) {
            ConsoleUI.printSearchEmptyState(keyword);
            return;
        }

        System.out.println();
        browseSearchResults(scanner, keyword, result.getMatchedArticles());
    }

    public void showStatisticsReport() {
        ArticleService.StatisticsReport report = articleService.generateStatisticsReport();

        if (report.getTotalCount() == 0) {
            ConsoleUI.printWarn("暂无历史文章，请先选择菜单 1 爬取最新资讯。");
            return;
        }

        ConsoleUI.printStatisticsReport(StatisticsReportFormatter.format(report));
    }

    public void browseArchive(Scanner scanner) {
        int pageNumber = 1;
        boolean browsing = true;

        while (browsing) {
            ArticleService.ArchivePageResult result =
                    articleService.getArchivePage(pageNumber, ARCHIVE_PAGE_SIZE);

            if (result.getTotalCount() == 0) {
                ConsoleUI.printWarn("暂无历史文章，请先选择菜单 1 爬取最新资讯。");
                return;
            }

            printArchivePage(result);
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

    private void printArchivePage(ArticleService.ArchivePageResult result) {
        ConsoleUI.printArchiveHeader(result.getTotalCount(), result.getCurrentPage(), result.getTotalPages());

        List<Article> articles = result.getArticles();
        for (int i = 0; i < articles.size(); i++) {
            Article article = articles.get(i);
            int articleNumber = (result.getCurrentPage() - 1) * ARCHIVE_PAGE_SIZE + i + 1;
            ConsoleUI.printArticleCard(article, articleNumber, "ARCHIVE");
        }
    }

    private void browseSearchResults(Scanner scanner, String keyword, List<Article> articles) {
        int pageNumber = 1;
        boolean browsing = true;

        while (browsing) {
            int totalPages = calculateTotalPages(articles.size(), SEARCH_PAGE_SIZE);
            int startIndex = (pageNumber - 1) * SEARCH_PAGE_SIZE;
            int endIndex = Math.min(startIndex + SEARCH_PAGE_SIZE, articles.size());

            ConsoleUI.printSearchResultHeader(keyword, articles.size(), pageNumber, totalPages);
            ConsoleUI.printSearchResultList(articles.subList(startIndex, endIndex), keyword, startIndex + 1);
            ConsoleUI.printSearchResultPrompt();

            String command = scanner.nextLine().trim().toLowerCase();

            switch (command) {
                case "n":
                    if (pageNumber < totalPages) {
                        pageNumber++;
                    } else {
                        ConsoleUI.printWarn("已经是最后一页。");
                    }
                    break;
                case "p":
                    if (pageNumber > 1) {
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

    private int calculateTotalPages(int totalCount, int pageSize) {
        return (totalCount + pageSize - 1) / pageSize;
    }

    private void checkSubscriptionMatches(List<Article> newArticles, List<Article> matchedArticles) {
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
}
