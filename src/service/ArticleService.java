package service;

import crawler.BaseCrawler;
import crawler.NewsCrawler;
import crawler.NoticeCrawler;
import model.Article;
import storage.FileStorage;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 文章业务类。
 * 负责把“爬取文章、读取历史、判断新增、保存文章”这些步骤组织起来。
 *
 * 可以把这个类理解成“调度员”：
 * - BaseCrawler 的子类只负责去对应栏目抓文章；
 * - FileStorage 只负责把数据存到文件、从文件读出来；
 * - ArticleService 负责把这些功能按正确顺序串起来，形成一个完整业务流程。
 */
public class ArticleService {
    private static final DateTimeFormatter CRAWL_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // 爬虫列表：用父类类型统一管理多个栏目爬虫，循环调用 crawl() 时体现多态。
    private List<BaseCrawler> crawlers = Arrays.asList(
            new NoticeCrawler(),
            new NewsCrawler()
    );

    // 存储对象：负责读取和保存本地 data 目录下的文章数据。
    private FileStorage fileStorage = new FileStorage();

    /**
     * 爬取官网资讯，并把新增文章保存到本地历史文件中。
     *
     * 返回值 CrawlResult 里会包含：
     * 1. 本次从官网一共爬到了多少篇文章；
     * 2. 其中有多少篇是以前没有保存过的新文章；
     * 3. 新文章的具体列表，方便 Main 打印给用户看。
     */
    public CrawlResult crawlAndSaveArticles() {
        // 1. 先读取上次爬取时间，方便 Main 在本次结果中展示。
        String lastCrawlTime = fileStorage.loadLastCrawlTime();

        // 2. 从官网多个栏目爬取本次文章。
        // List<Article> 表示“文章列表”，里面可以按顺序保存很多个 Article 对象。
        List<Article> crawledArticles = new ArrayList<>();
        for (BaseCrawler crawler : crawlers) {
            crawledArticles.addAll(crawler.crawl());
        }

        // 3. 从本地文件读取历史文章。
        // oldArticles 代表之前已经保存过的文章，用来和本次爬取结果做对比。
        List<Article> oldArticles = fileStorage.loadArticles();

        // 4. 把历史文章的 url 放入 Set，方便快速判断是否已经存在。
        // Set 的特点是“不允许重复”，并且 contains 查询速度通常比 List 更快。
        // 这里把 url 当作文章的唯一标识：如果两篇文章 url 一样，就认为它们是同一篇。
        Set<String> oldUrls = new HashSet<>();
        for (Article article : oldArticles) {
            // 有些异常数据可能没有 url，所以先判断不为 null、也不是空字符串。
            // 这样可以避免 NullPointerException，也避免把空链接加入 oldUrls。
            if (article.getUrl() != null && !article.getUrl().isEmpty()) {
                oldUrls.add(article.getUrl());
            }
        }

        // 5. 找出本次新增文章。
        // newArticles 专门保存“本次爬到了，但历史文件里没有”的文章。
        List<Article> newArticles = new ArrayList<>();
        for (Article article : crawledArticles) {
            String url = article.getUrl();

            // 判断条件含义：
            // - url != null：链接不是空对象；
            // - !url.isEmpty()：链接不是空字符串；
            // - !oldUrls.contains(url)：历史文章中还没有这个链接。
            if (url != null && !url.isEmpty() && !oldUrls.contains(url)) {
                newArticles.add(article);

                // 立刻把新文章的 url 加入 oldUrls。
                // 这样如果本次爬取结果里本身出现重复文章，也不会重复加入 newArticles。
                oldUrls.add(url);
            }
        }

        // 6. 合并新增文章和历史文章。新增文章放前面，查看历史时更容易看到最新内容。
        List<Article> allArticles = new ArrayList<>();

        // 先放新增文章，所以文件重新读取出来时，最新内容会排在前面。
        allArticles.addAll(newArticles);

        // 再放旧文章，保留以前已经保存过的历史记录。
        allArticles.addAll(oldArticles);

        // 7. 保存回 data/articles.dat。
        // saveArticles 会覆盖原来的文章文件，所以这里保存的是“新文章 + 旧文章”的完整列表。
        boolean saved = fileStorage.saveArticles(allArticles);
        if (saved && !crawledArticles.isEmpty()) {
            fileStorage.saveLastCrawlTime(LocalDateTime.now().format(CRAWL_TIME_FORMATTER));
        }

        // 把本次爬取结果包装成一个对象返回给 Main，Main 就可以负责显示结果。
        return new CrawlResult(crawledArticles.size(), newArticles.size(), newArticles, lastCrawlTime);
    }

    /**
     * 根据关键词搜索本地已经保存的历史文章。
     * 搜索范围由 Article.containsKeyword() 负责，包括标题、摘要和来源。
     */
    public SearchResult searchArticlesByKeyword(String keyword) {
        // 先从本地文件读取全部历史文章。
        List<Article> allArticles = fileStorage.loadArticles();

        // matchedArticles 用来保存所有匹配关键词的文章。
        List<Article> matchedArticles = new ArrayList<>();

        // 如果关键词为空，就直接返回空结果，不做无意义搜索。
        if (keyword == null || keyword.trim().isEmpty()) {
            return new SearchResult(allArticles.size(), matchedArticles);
        }

        // 遍历历史文章，复用 Article 自己的关键词判断方法。
        for (Article article : allArticles) {
            if (article.containsKeyword(keyword)) {
                matchedArticles.add(article);
            }
        }

        return new SearchResult(allArticles.size(), matchedArticles);
    }

    /**
     * 生成历史文章统计报告。
     *
     * 统计数据全部来自本地文件：
     * 1. data/articles.dat 中保存的历史文章；
     * 2. data/subscriptions.txt 中保存的订阅关键词。
     *
     * Main 只负责展示这里返回的结果，不直接参与统计规则。
     */
    public StatisticsReport generateStatisticsReport() {
        List<Article> allArticles = fileStorage.loadArticles();
        List<String> subscriptionKeywords = loadSubscriptionKeywords();
        String lastCrawlTime = fileStorage.loadLastCrawlTime();

        Map<String, Long> sourceCounts = countArticlesBySource(allArticles);
        Map<String, Long> keywordHitCounts = countKeywordHits(allArticles, subscriptionKeywords);
        List<Article> recentArticles = findRecentArticles(allArticles);

        return new StatisticsReport(
                allArticles.size(),
                sourceCounts,
                keywordHitCounts,
                recentArticles,
                lastCrawlTime
        );
    }

    /**
     * 获取历史归档文章。
     *
     * 数据只来自 data/articles.dat，不会重新访问官网。
     * 默认按发布日期倒序排列；日期为空或格式异常的文章会排在后面。
     */
    public List<Article> getArchivedArticles() {
        List<Article> allArticles = fileStorage.loadArticles();

        return allArticles.stream()
                .filter(article -> article != null)
                .sorted(Comparator.comparing(
                        (Article article) -> parsePublishDate(article.getPublishDate())
                ).reversed())
                .collect(Collectors.toList());
    }

    /**
     * 获取历史归档的某一页。
     *
     * pageNumber 从 1 开始；如果传入页码过小或过大，会自动修正到有效范围。
     */
    public ArchivePageResult getArchivePage(int pageNumber, int pageSize) {
        List<Article> archivedArticles = getArchivedArticles();

        if (pageSize <= 0) {
            pageSize = 10;
        }

        int totalCount = archivedArticles.size();
        int totalPages = (int) Math.ceil((double) totalCount / pageSize);

        if (totalPages == 0) {
            return new ArchivePageResult(new ArrayList<>(), 1, 0, totalCount, false, false);
        }

        int currentPage = pageNumber;
        if (currentPage < 1) {
            currentPage = 1;
        }
        if (currentPage > totalPages) {
            currentPage = totalPages;
        }

        int fromIndex = (currentPage - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, totalCount);
        List<Article> pageArticles = archivedArticles.subList(fromIndex, toIndex);

        return new ArchivePageResult(
                pageArticles,
                currentPage,
                totalPages,
                totalCount,
                currentPage > 1,
                currentPage < totalPages
        );
    }

    /**
     * 读取订阅关键词，并过滤掉空关键词。
     */
    private List<String> loadSubscriptionKeywords() {
        return fileStorage.loadSubscriptions()
                .stream()
                .map(this::cleanText)
                .filter(keyword -> !keyword.isEmpty())
                .sorted()
                .collect(Collectors.toList());
    }

    /**
     * 按文章来源/栏目统计文章数量，并按数量从多到少排序。
     *
     * groupingBy 和 counting 是 Stream API 中常用的“分组计数”写法：
     * - groupingBy 负责把同一栏目分到一组；
     * - counting 负责统计每一组里有多少篇文章。
     */
    private Map<String, Long> countArticlesBySource(List<Article> articles) {
        return articles.stream()
                .filter(article -> article != null)
                .collect(Collectors.groupingBy(
                        article -> getDisplayText(article.getSource(), "未知栏目"),
                        Collectors.counting()
                ))
                .entrySet()
                .stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (oldValue, newValue) -> oldValue,
                        LinkedHashMap::new
                ));
    }

    /**
     * 统计每个订阅关键词在历史文章标题、摘要、来源中出现了多少次。
     *
     * 这里保留命中次数为 0 的关键词，方便用户知道哪些订阅词目前还没有历史命中。
     */
    private Map<String, Long> countKeywordHits(List<Article> articles, List<String> keywords) {
        return keywords.stream()
                .collect(Collectors.toMap(
                        keyword -> keyword,
                        keyword -> articles.stream()
                                .filter(article -> article != null)
                                .mapToLong(article -> countKeywordInArticle(article, keyword))
                                .sum(),
                        (oldValue, newValue) -> oldValue,
                        LinkedHashMap::new
                ))
                .entrySet()
                .stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (oldValue, newValue) -> oldValue,
                        LinkedHashMap::new
                ));
    }

    /**
     * 找出最近发布的 5 篇文章。
     *
     * 日期格式正常时使用 LocalDate 排序；如果日期为空或格式异常，就把它排在后面。
     */
    private List<Article> findRecentArticles(List<Article> articles) {
        return articles.stream()
                .filter(article -> article != null)
                .sorted(Comparator.comparing(
                        (Article article) -> parsePublishDate(article.getPublishDate())
                ).reversed())
                .limit(5)
                .collect(Collectors.toList());
    }

    /**
     * 统计某个关键词在单篇文章中出现的次数。
     */
    private long countKeywordInArticle(Article article, String keyword) {
        String lowerKeyword = cleanText(keyword).toLowerCase(Locale.ROOT);

        if (lowerKeyword.isEmpty()) {
            return 0;
        }

        return countKeywordInText(article.getTitle(), lowerKeyword)
                + countKeywordInText(article.getSummary(), lowerKeyword)
                + countKeywordInText(article.getSource(), lowerKeyword);
    }

    /**
     * 统计某个关键词在一段文本中出现的次数，忽略大小写。
     */
    private long countKeywordInText(String text, String lowerKeyword) {
        String lowerText = cleanText(text).toLowerCase(Locale.ROOT);

        if (lowerText.isEmpty() || lowerKeyword.isEmpty()) {
            return 0;
        }

        long count = 0;
        int index = lowerText.indexOf(lowerKeyword);

        while (index != -1) {
            count++;
            index = lowerText.indexOf(lowerKeyword, index + lowerKeyword.length());
        }

        return count;
    }

    /**
     * 把字符串转换成 LocalDate，无法转换时返回最小日期，方便排序时排到最后。
     */
    private LocalDate parsePublishDate(String publishDate) {
        String cleanDate = cleanText(publishDate);

        if (cleanDate.isEmpty()) {
            return LocalDate.MIN;
        }

        try {
            return LocalDate.parse(cleanDate);
        } catch (DateTimeParseException e) {
            return LocalDate.MIN;
        }
    }

    /**
     * 清理字符串。null 会被当作空字符串处理，避免空字段导致程序报错。
     */
    private String cleanText(String text) {
        if (text == null) {
            return "";
        }

        return text.trim();
    }

    /**
     * 获取用于展示或统计的文本。字段为空时使用默认说明。
     */
    private String getDisplayText(String text, String defaultText) {
        String cleanValue = cleanText(text);

        if (cleanValue.isEmpty()) {
            return defaultText;
        }

        return cleanValue;
    }

    /**
     * 保存一次爬取的结果，方便 Main 中显示。
     *
     * static class 表示这是 ArticleService 里面定义的一个“小类”。
     * 它只用来描述 crawlAndSaveArticles() 方法的返回结果，不负责复杂业务。
     */
    public static class CrawlResult {
        // 本次从官网爬到的文章总数，不代表新增数量。
        private int totalCount;

        // 本次新增文章数量，也就是以前本地文件里没有的文章数量。
        private int newCount;

        // 本次新增文章列表，Main 会遍历它并打印标题、日期、链接。
        private List<Article> newArticles;

        // 本次爬取开始前，文件中保存的上次爬取时间。
        private String lastCrawlTime;

        /**
         * 构造方法：创建 CrawlResult 对象时，把结果值一次性传进来。
         */
        public CrawlResult(int totalCount, int newCount, List<Article> newArticles, String lastCrawlTime) {
            this.totalCount = totalCount;
            this.newCount = newCount;
            this.newArticles = newArticles;
            this.lastCrawlTime = lastCrawlTime;
        }

        /**
         * 获取本次爬取到的文章总数。
         */
        public int getTotalCount() {
            return totalCount;
        }

        /**
         * 获取本次新增文章数量。
         */
        public int getNewCount() {
            return newCount;
        }

        /**
         * 获取本次新增文章列表。
         */
        public List<Article> getNewArticles() {
            return newArticles;
        }

        /**
         * 获取上次爬取时间。
         */
        public String getLastCrawlTime() {
            return lastCrawlTime;
        }
    }

    /**
     * 保存一次关键词搜索的结果，方便 Main 区分“没有历史文章”和“没有匹配结果”。
     */
    public static class SearchResult {
        // 本地历史文章总数。
        private int totalCount;

        // 匹配关键词的文章列表。
        private List<Article> matchedArticles;

        /**
         * 构造方法：创建 SearchResult 对象时，把历史总数和匹配列表传进来。
         */
        public SearchResult(int totalCount, List<Article> matchedArticles) {
            this.totalCount = totalCount;
            this.matchedArticles = matchedArticles;
        }

        /**
         * 获取本地历史文章总数。
         */
        public int getTotalCount() {
            return totalCount;
        }

        /**
         * 获取匹配关键词的文章列表。
         */
        public List<Article> getMatchedArticles() {
            return matchedArticles;
        }
    }

    /**
     * 保存历史归档分页结果，方便 Main 只负责展示和读取用户命令。
     */
    public static class ArchivePageResult {
        // 当前页的文章列表。
        private List<Article> articles;

        // 当前页码，从 1 开始。
        private int currentPage;

        // 总页数。
        private int totalPages;

        // 历史文章总数。
        private int totalCount;

        // 是否还有上一页。
        private boolean hasPreviousPage;

        // 是否还有下一页。
        private boolean hasNextPage;

        /**
         * 构造方法：创建分页结果时，把页面信息一次性传入。
         */
        public ArchivePageResult(List<Article> articles,
                                 int currentPage,
                                 int totalPages,
                                 int totalCount,
                                 boolean hasPreviousPage,
                                 boolean hasNextPage) {
            this.articles = articles;
            this.currentPage = currentPage;
            this.totalPages = totalPages;
            this.totalCount = totalCount;
            this.hasPreviousPage = hasPreviousPage;
            this.hasNextPage = hasNextPage;
        }

        /**
         * 获取当前页文章列表。
         */
        public List<Article> getArticles() {
            return articles;
        }

        /**
         * 获取当前页码。
         */
        public int getCurrentPage() {
            return currentPage;
        }

        /**
         * 获取总页数。
         */
        public int getTotalPages() {
            return totalPages;
        }

        /**
         * 获取历史文章总数。
         */
        public int getTotalCount() {
            return totalCount;
        }

        /**
         * 判断是否有上一页。
         */
        public boolean hasPreviousPage() {
            return hasPreviousPage;
        }

        /**
         * 判断是否有下一页。
         */
        public boolean hasNextPage() {
            return hasNextPage;
        }
    }

    /**
     * 保存统计报告结果，方便 Main 展示。
     */
    public static class StatisticsReport {
        // 历史文章总数。
        private int totalCount;

        // 各栏目文章数量，已经按数量从多到少排好序。
        private Map<String, Long> sourceCounts;

        // 订阅关键词命中次数，已经按次数从多到少排好序。
        private Map<String, Long> keywordHitCounts;

        // 最近发布的文章列表，最多 5 篇，已经按发布日期倒序排好。
        private List<Article> recentArticles;

        // data/last_crawl.txt 中保存的最近一次成功爬取时间。
        private String lastCrawlTime;

        /**
         * 构造方法：创建 StatisticsReport 时，把统计结果一次性传入。
         */
        public StatisticsReport(int totalCount,
                                Map<String, Long> sourceCounts,
                                Map<String, Long> keywordHitCounts,
                                List<Article> recentArticles,
                                String lastCrawlTime) {
            this.totalCount = totalCount;
            this.sourceCounts = sourceCounts;
            this.keywordHitCounts = keywordHitCounts;
            this.recentArticles = recentArticles;
            this.lastCrawlTime = lastCrawlTime;
        }

        /**
         * 获取历史文章总数。
         */
        public int getTotalCount() {
            return totalCount;
        }

        /**
         * 获取各栏目文章数量统计。
         */
        public Map<String, Long> getSourceCounts() {
            return sourceCounts;
        }

        /**
         * 获取订阅关键词命中次数统计。
         */
        public Map<String, Long> getKeywordHitCounts() {
            return keywordHitCounts;
        }

        /**
         * 获取最近发布的文章列表。
         */
        public List<Article> getRecentArticles() {
            return recentArticles;
        }

        /**
         * 获取最近一次成功爬取时间。
         */
        public String getLastCrawlTime() {
            return lastCrawlTime;
        }
    }
}
