package ui;

import model.Article;
import service.ArticleService;

import java.util.List;
import java.util.Map;

/**
 * 把统计数据转换成控制台报告文本。
 */
public final class StatisticsReportFormatter {
    private StatisticsReportFormatter() {
    }

    public static String format(ArticleService.StatisticsReport report) {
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
}
