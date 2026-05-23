package crawler;

/**
 * 爬取湖北第二师范学院官网“通知公告”列表。
 */
public class NoticeCrawler extends BaseCrawler {
    // 学校官网“通知公告”栏目地址。
    private static final String NOTICE_URL = "https://www.hue.edu.cn/14857/list.htm";

    /**
     * 返回栏目名称。
     */
    @Override
    protected String getColumnName() {
        return "通知公告";
    }

    /**
     * 返回栏目地址。
     */
    @Override
    protected String getColumnUrl() {
        return NOTICE_URL;
    }
}
