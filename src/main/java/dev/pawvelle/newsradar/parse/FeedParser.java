package dev.pawvelle.newsradar.parse;

import dev.pawvelle.newsradar.util.Text;
import dev.pawvelle.newsradar.util.Urls;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;

import java.util.ArrayList;
import java.util.List;

public final class FeedParser {
    public List<ParsedItem> parse(String xml) {
        if (xml == null || xml.isBlank()) {
            throw new ParseException("Feed 内容为空");
        }
        Document document = Jsoup.parse(xml, "", Parser.xmlParser());
        List<Element> items = document.getElementsByTag("item");
        if (!items.isEmpty()) {
            return readEntries(items, true);
        }
        List<Element> entries = document.getElementsByTag("entry");
        if (!entries.isEmpty()) {
            return readEntries(entries, false);
        }
        if (document.getElementsByTag("rss").isEmpty()
                && document.getElementsByTag("feed").isEmpty()
                && document.getElementsByTag("channel").isEmpty()) {
            throw new ParseException("无法识别的 Feed");
        }
        return List.of();
    }

    private static List<ParsedItem> readEntries(List<Element> entries, boolean rss) {
        List<ParsedItem> items = new ArrayList<>();
        for (Element entry : entries) {
            String title = Text.clean(text(entry, "title"));
            String fetchUrl = rss ? rssLink(entry) : atomLink(entry);
            if (title.isBlank() || fetchUrl.isBlank()) {
                continue;
            }
            String content = plain(firstText(entry, "encoded", "content", "description", "summary"));
            String summary = plain(firstText(entry, "description", "summary"));
            if (summary.isBlank()) {
                summary = content;
            }
            String dateText = firstText(entry, "pubDate", "published", "updated", "date");
            items.add(new ParsedItem(
                    title,
                    fetchUrl,
                    Urls.canonical(fetchUrl),
                    DateParser.parse(dateText),
                    Text.excerpt(summary, 280),
                    Text.body(content)
            ));
        }
        return List.copyOf(items);
    }

    private static String rssLink(Element item) {
        Element link = item.getElementsByTag("link").first();
        if (link == null) {
            return "";
        }
        String text = Text.clean(link.text());
        if (!text.isBlank()) {
            return text;
        }
        return Text.clean(link.attr("href"));
    }

    private static String atomLink(Element entry) {
        String fallback = "";
        for (Element link : entry.getElementsByTag("link")) {
            String href = Text.clean(link.attr("href"));
            if (href.isBlank()) {
                continue;
            }
            String rel = link.attr("rel");
            if (rel.isBlank() || "alternate".equals(rel)) {
                return href;
            }
            if (fallback.isBlank()) {
                fallback = href;
            }
        }
        return fallback;
    }

    private static String text(Element element, String tag) {
        Element child = element.getElementsByTag(tag).first();
        if (child != null && !child.text().isBlank()) {
            return child.text();
        }
        for (Element descendant : element.getAllElements()) {
            if (descendant == element) {
                continue;
            }
            String name = descendant.tagName();
            int colon = name.indexOf(':');
            String local = colon >= 0 ? name.substring(colon + 1) : name;
            if (local.equalsIgnoreCase(tag) && !descendant.text().isBlank()) {
                return descendant.text();
            }
        }
        return "";
    }

    private static String firstText(Element element, String... tags) {
        for (String tag : tags) {
            String value = text(element, tag);
            if (!value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private static String plain(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return Jsoup.parse(html).text();
    }
}
