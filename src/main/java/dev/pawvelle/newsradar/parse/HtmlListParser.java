package dev.pawvelle.newsradar.parse;

import dev.pawvelle.newsradar.config.SourceDefinition;
import dev.pawvelle.newsradar.util.Text;
import dev.pawvelle.newsradar.util.Urls;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

public final class HtmlListParser {
    public List<ParsedItem> parse(String html, String baseUrl, SourceDefinition source) {
        Document document = Jsoup.parse(html == null ? "" : html, baseUrl == null ? "" : baseUrl);
        List<ParsedItem> items = new ArrayList<>();
        for (Element item : document.select(source.itemSelector())) {
            ParsedItem parsed = parseItem(item, baseUrl, source);
            if (parsed != null) {
                items.add(parsed);
            }
        }
        return List.copyOf(items);
    }

    private static ParsedItem parseItem(Element item, String baseUrl, SourceDefinition source) {
        Element titleElement = first(item, source.titleSelector());
        Element linkElement = first(item, source.linkSelector());
        if (linkElement == null) {
            linkElement = titleElement;
        }
        if (titleElement == null) {
            titleElement = linkElement;
        }
        if (linkElement == null) {
            return null;
        }
        String fetchUrl = href(linkElement, baseUrl);
        if (fetchUrl.isBlank() || fetchUrl.startsWith("javascript:") || fetchUrl.startsWith("mailto:")) {
            return null;
        }
        String title = titleOf(titleElement);
        if (title.isBlank()) {
            title = titleOf(linkElement);
        }
        if (title.isBlank()) {
            return null;
        }
        String dateText = text(item, source.dateSelector());
        if (dateText.isBlank()) {
            dateText = item.text();
        }
        String excerpt = text(item, source.listContentSelector());
        return new ParsedItem(
                title,
                fetchUrl,
                Urls.canonical(fetchUrl),
                DateParser.parse(dateText),
                excerpt,
                ""
        );
    }

    private static Element first(Element item, String selector) {
        if (selector == null || selector.isBlank()) {
            return null;
        }
        return item.selectFirst(selector);
    }

    private static String titleOf(Element element) {
        if (element == null) {
            return "";
        }
        String titled = Text.clean(element.attr("title"));
        if (!titled.isBlank()) {
            return titled;
        }
        return Text.clean(element.text());
    }

    private static String text(Element item, String selector) {
        if (selector == null || selector.isBlank()) {
            return "";
        }
        Element element = item.selectFirst(selector);
        return element == null ? "" : Text.clean(element.text());
    }

    private static String href(Element element, String baseUrl) {
        Element link = element.hasAttr("href") ? element : element.selectFirst("a[href]");
        if (link == null) {
            link = element.closest("a[href]");
        }
        if (link == null) {
            return "";
        }
        String absolute = link.absUrl("href");
        if (!absolute.isBlank()) {
            return absolute;
        }
        String raw = link.attr("href").trim();
        if (raw.isBlank() || baseUrl == null || baseUrl.isBlank()) {
            return raw;
        }
        try {
            return URI.create(baseUrl).resolve(raw).toString();
        } catch (IllegalArgumentException ex) {
            return raw;
        }
    }
}
