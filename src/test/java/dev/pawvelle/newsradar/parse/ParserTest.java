package dev.pawvelle.newsradar.parse;

import dev.pawvelle.newsradar.config.SourceDefinition;
import dev.pawvelle.newsradar.config.SourceType;
import dev.pawvelle.newsradar.support.Fixtures;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParserTest {
    private final SourceDefinition hue = new SourceDefinition(
            "hue-notice",
            "通知公告",
            SourceType.HTML,
            true,
            "https://www.hue.edu.cn/14857/list.htm",
            "https://www.hue.edu.cn/14857/list{page}.htm",
            3,
            ".col_news_list ul.news_list li.news",
            ".news_title a",
            ".news_title a",
            ".news_meta",
            "",
            ".wp_articlecontent",
            true
    );

    @Test
    void parsesHtmlListDatesAndAbsoluteLinks() {
        List<ParsedItem> items = new HtmlListParser().parse(
                Fixtures.text("hue-list.html"),
                "https://www.hue.edu.cn/14857/list.htm",
                hue
        );

        assertEquals(3, items.size());
        assertEquals("关于元旦放假的通知", items.get(0).title());
        assertEquals("https://www.hue.edu.cn/info/100.htm", items.get(0).fetchUrl());
        assertEquals(LocalDate.of(2024, 12, 20), items.get(0).publishDate());
        assertEquals("https://mp.weixin.qq.com/s/abc", items.get(1).canonicalUrl());
        assertEquals(LocalDate.of(2024, 12, 18), items.get(1).publishDate());
        assertEquals("https://www.hue.edu.cn/info/100.htm", items.get(2).canonicalUrl());
    }

    @Test
    void parsesDetailBodyAndDropsScripts() {
        String body = new HtmlDetailParser().parseBody(Fixtures.text("hue-detail.html"), ".wp_articlecontent");

        assertTrue(body.contains("学校定于元旦放假三天。"));
        assertTrue(body.contains("请各单位安排好值班。"));
        assertTrue(!body.contains("alert"));
    }

    @Test
    void treatsWeChatGateAsEmptyBody() {
        assertEquals("", new HtmlDetailParser().parseBody(Fixtures.text("weixin.html"), ".wp_articlecontent"));
    }

    @Test
    void parsesRssAndAtom() {
        List<ParsedItem> rss = new FeedParser().parse(Fixtures.text("sample.rss"));
        assertEquals(2, rss.size());
        assertEquals("RSS 标题 Alpha", rss.get(0).title());
        assertEquals("https://example.com/a", rss.get(0).canonicalUrl());
        assertEquals(LocalDate.of(2024, 10, 2), rss.get(0).publishDate());
        assertTrue(rss.get(0).excerpt().contains("Alpha 摘要内容"));
        assertTrue(rss.get(1).body().contains("编码正文奖学金"));

        List<ParsedItem> atom = new FeedParser().parse(Fixtures.text("sample.atom"));
        assertEquals(1, atom.size());
        assertEquals("Atom 标题", atom.get(0).title());
        assertEquals("https://example.com/atom-1", atom.get(0).fetchUrl());
        assertEquals(LocalDate.of(2024, 11, 5), atom.get(0).publishDate());
        assertTrue(atom.get(0).body().contains("Atom 正文"));
    }

    @Test
    void parsesCommonDatesAndRejectsGarbage() {
        assertEquals(LocalDate.of(2024, 3, 8), DateParser.parse("2024/03/08"));
        assertEquals(LocalDate.of(2024, 5, 1), DateParser.parse("2024年5月1日"));
        assertNull(DateParser.parse("没有日期"));
        assertNull(DateParser.parse(""));
    }
}
