package app;

import service.SubscriptionService;
import ui.ConsoleUI;

import java.util.List;
import java.util.Scanner;

/**
 * 订阅关键词相关控制台流程。
 */
public class SubscriptionConsoleController {
    private final SubscriptionService subscriptionService;

    public SubscriptionConsoleController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    public void manageSubscriptions(Scanner scanner) {
        boolean managing = true;

        while (managing) {
            ConsoleUI.printSubscriptionMenu();
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    showSubscriptionKeywords();
                    break;
                case "2":
                    addSubscriptionKeyword(scanner);
                    break;
                case "3":
                    deleteSubscriptionKeyword(scanner);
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

    private void showSubscriptionKeywords() {
        List<String> keywords = subscriptionService.getAllKeywords();
        ConsoleUI.printSubscriptions(keywords);
    }

    private void addSubscriptionKeyword(Scanner scanner) {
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

    private void deleteSubscriptionKeyword(Scanner scanner) {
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
