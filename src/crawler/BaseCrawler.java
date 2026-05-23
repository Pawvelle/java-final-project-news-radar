package crawler;

import exception.CrawlException;
import model.Article;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 官网栏目爬虫抽象父类。
 *
 * 子类只需要说明“爬哪个栏目”，公共的请求、解析、日期提取和文章封装逻辑都放在这里。
 */
public abstract class BaseCrawler {
    // 学校官网列表页当前正文文章结构：ul.news_list 下的 li.news。
    private static final String ARTICLE_ITEM_SELECTOR = ".col_news_list ul.news_list li.news";
    private static final String TITLE_LINK_SELECTOR = ".news_title a[href]";
    private static final String DATE_SELECTOR = ".news_meta";
    private static final Pattern DATE_PATTERN = Pattern.compile("(20\\d{2}-\\d{2}-\\d{2})");
    private static final DateTimeFormatter CRAWL_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int TIMEOUT_MILLIS = 10000;

    /**
     * 统一爬取入口。
     */
    public List<Article> crawl() {
        try {
            Document document = requestDocument();
            List<Article> articles = parseArticleList(document);

            if (articles.isEmpty()) {
                throw new CrawlException(getColumnName() + "页面未解析到文章，页面结构可能发生变化。");
            }

            return articles;
        } catch (CrawlException e) {
            handleCrawlError(e);
        } catch (Exception e) {
            handleCrawlError(new CrawlException("访问或解析" + getColumnName() + "失败。", e));
        }

        return new ArrayList<>();
    }

    /**
     * 子类提供栏目名称，例如“通知公告”“学校要闻”。
     */
    protected abstract String getColumnName();

    /**
     * 子类提供栏目 URL。
     */
    protected abstract String getColumnUrl();

    /**
     * 请求栏目页面。
     */
    protected Document requestDocument() throws Exception {
        return Jsoup.connect(getColumnUrl())
                .timeout(TIMEOUT_MILLIS)
                .get();
    }

    /**
     * 解析文章列表。
     */
    protected List<Article> parseArticleList(Document document) {
        List<Article> articles = new ArrayList<>();
        Elements items = document.select(ARTICLE_ITEM_SELECTOR);
        String crawlTime = LocalDateTime.now().format(CRAWL_TIME_FORMATTER);

        for (Element item : items) {
            Article article = parseArticleItem(item, crawlTime);
            if (article != null) {
                articles.add(article);
            }
        }

        return articles;
    }

    /**
     * 解析单条文章。
     */
    protected Article parseArticleItem(Element item, String crawlTime) {
        Element link = item.selectFirst(TITLE_LINK_SELECTOR);
        if (link == null) {
            return null;
        }

        String title = cleanText(link.attr("title"));
        if (title.isEmpty()) {
            title = cleanText(link.text());
        }

        String url = cleanText(link.absUrl("href"));
        String publishDate = parsePublishDate(item);

        if (title.isEmpty() || url.isEmpty()) {
            return null;
        }

        return new Article(title, url, getColumnName(), publishDate, "", crawlTime);
    }

    /**
     * 优先读取页面中的日期节点；如果节点不存在，再从整条列表文本中匹配日期。
     */
    protected String parsePublishDate(Element item) {
        Element dateElement = item.selectFirst(DATE_SELECTOR);
        String dateText = dateElement == null ? "" : dateElement.text();

        if (dateText.isEmpty()) {
            dateText = item.text();
        }

        Matcher matcher = DATE_PATTERN.matcher(dateText);
        if (matcher.find()) {
            return matcher.group(1);
        }

        return "";
    }

    /**
     * 统一处理爬虫异常，使用 CrawlException 保留底层错误信息。
     */
    protected void handleCrawlError(CrawlException crawlException) {
        String detail = crawlException.getCause() == null
                ? crawlException.getMessage()
                : crawlException.getCause().getMessage();
        System.out.println("爬取" + getColumnName() + "失败，请检查网络或稍后重试。错误信息：" + detail);
    }

    /**
     * 清理字符串。null 会被当作空字符串处理。
     */
    protected String cleanText(String text) {
        if (text == null) {
            return "";
        }

        return text.trim();
    }
}
