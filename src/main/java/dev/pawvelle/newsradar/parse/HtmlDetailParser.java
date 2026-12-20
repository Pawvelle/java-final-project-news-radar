package dev.pawvelle.newsradar.parse;

import dev.pawvelle.newsradar.util.Text;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;

import java.util.Set;

public final class HtmlDetailParser {
    private static final Set<String> BLOCKS = Set.of(
            "p", "div", "li", "h1", "h2", "h3", "h4", "tr", "br", "section", "article", "blockquote"
    );
    private static final String[] BLOCKED_PHRASES = {
            "请在微信客户端打开",
            "请在微信中打开",
            "环境异常",
            "去微信打开"
    };

    public String parseBody(String html, String selector) {
        Document document = Jsoup.parse(html == null ? "" : html);
        document.select("script, style, noscript, iframe").remove();
        Element content = selectContent(document, selector);
        if (content == null) {
            return "";
        }
        String body = extract(content);
        if (blocked(body)) {
            return "";
        }
        return body;
    }

    private static Element selectContent(Document document, String selector) {
        if (selector != null && !selector.isBlank()) {
            Element selected = document.selectFirst(selector);
            if (selected != null) {
                return selected;
            }
        }
        Element article = document.selectFirst("article");
        if (article != null) {
            return article;
        }
        Element main = document.selectFirst("main");
        if (main != null) {
            return main;
        }
        return document.body();
    }

    private static boolean blocked(String body) {
        for (String phrase : BLOCKED_PHRASES) {
            if (body.contains(phrase)) {
                return true;
            }
        }
        return false;
    }

    private static String extract(Element element) {
        StringBuilder builder = new StringBuilder();
        append(element, builder);
        return Text.body(builder.toString());
    }

    private static void append(Node node, StringBuilder builder) {
        if (node instanceof TextNode textNode) {
            builder.append(textNode.text());
            return;
        }
        if (!(node instanceof Element element)) {
            return;
        }
        String name = element.normalName();
        if (name.equals("script") || name.equals("style") || name.equals("noscript")) {
            return;
        }
        boolean block = BLOCKS.contains(name);
        if (block) {
            builder.append('\n');
        }
        for (Node child : element.childNodes()) {
            append(child, builder);
        }
        if (block) {
            builder.append('\n');
        }
    }
}
