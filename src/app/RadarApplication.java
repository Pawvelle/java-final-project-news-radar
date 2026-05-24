package app;

import service.ArticleService;
import service.SubscriptionService;
import ui.ConsoleUI;

import java.util.Scanner;

/**
 * 控制台应用入口，负责主菜单循环和各功能模块之间的跳转。
 */
public class RadarApplication {
    private final ArticleConsoleController articleController;
    private final SubscriptionConsoleController subscriptionController;

    public RadarApplication() {
        ArticleService articleService = new ArticleService();
        SubscriptionService subscriptionService = new SubscriptionService();

        this.articleController = new ArticleConsoleController(articleService, subscriptionService);
        this.subscriptionController = new SubscriptionConsoleController(subscriptionService);
    }

    public void run() {
        Scanner scanner = new Scanner(System.in);
        boolean running = true;

        while (running) {
            ConsoleUI.printMainMenu();
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    articleController.crawlLatestArticles();
                    break;
                case "2":
                    articleController.searchArticles(scanner);
                    break;
                case "3":
                    subscriptionController.manageSubscriptions(scanner);
                    break;
                case "4":
                    articleController.showStatisticsReport();
                    break;
                case "5":
                    articleController.browseArchive(scanner);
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
}
