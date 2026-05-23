package crawler;

/**
 * 爬取湖北第二师范学院官网“学校要闻”列表。
 */
public class NewsCrawler extends BaseCrawler {
    // 学校官网“学校要闻”栏目地址。
    private static final String NEWS_URL = "https://www.hue.edu.cn/14852/list.htm";

    /**
     * 返回栏目名称。
     */
    @Override
    protected String getColumnName() {
        return "学校要闻";
    }

    /**
     * 返回栏目地址。
     */
    @Override
    protected String getColumnUrl() {
        return NEWS_URL;
    }
}
