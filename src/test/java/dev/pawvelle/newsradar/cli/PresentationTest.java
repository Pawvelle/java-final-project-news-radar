package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.domain.Article;
import dev.pawvelle.newsradar.cli.widget.Widgets;
import dev.pawvelle.newsradar.util.DisplayWidth;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PresentationTest {
    @Test
    void measuresCjkAndIgnoresColor() {
        assertEquals(4, DisplayWidth.width("资讯"));
        assertEquals(5, DisplayWidth.width("A资讯"));
        assertEquals(2, DisplayWidth.width("Ａ"));
        assertEquals(4, DisplayWidth.width("\u001B[33m资讯\u001B[0m"));
        assertEquals(1, DisplayWidth.width("e\u0301"));
    }

    @Test
    void alignsTableByDisplayWidth() {
        String table = Table.render(
                List.of("编号", "日期", "来源", "标题"),
                List.of(
                        List.of("1", "2024-12-20", "通知", "放假通知"),
                        List.of("12", "2024-01-02", "学校要闻", "A very long english title that should shrink")
                ),
                new boolean[]{true, false, false, false},
                48,
                3
        );
        String[] lines = table.split("\n", -1);
        int width = DisplayWidth.width(lines[0]);
        for (String line : lines) {
            assertEquals(width, DisplayWidth.width(line), line);
        }
        assertTrue(table.contains("..."));
        assertTrue(lines[2].endsWith("放假通知") || lines[2].contains("放假通知"));
    }

    @Test
    void welcomeCardAndMascotKeepAStableWidth() {
        String[] settled = WelcomeCard.PIXELS[WelcomeCard.PIXELS.length - 1];
        assertTrue(settled[5].contains("H"));
        assertTrue(settled[6].contains("E"));
        assertFalse(WelcomeCard.PIXELS[1][5].contains("H"));
        for (String[] frame : WelcomeCard.PIXELS) {
            assertEquals(16, frame.length);
            for (String row : frame) {
                assertEquals(WelcomeCard.MASCOT_WIDTH, row.length(), row);
            }
            for (String line : WelcomeCard.raster(frame, false)) {
                assertEquals(WelcomeCard.MASCOT_WIDTH, DisplayWidth.width(line), line);
            }
        }
        List<String> card = WelcomeCard.render(
                WelcomeCard.PIXELS.length - 1,
                "1.0.0",
                "config/sources.json",
                "data/news-radar.db",
                2,
                27,
                false
        );
        int width = DisplayWidth.width(card.get(0));
        for (String line : card) {
            assertEquals(width, DisplayWidth.width(line), line);
        }
        String drawn = String.join("\n", card);
        assertTrue(drawn.contains("News Radar"));
        assertTrue(drawn.contains("资讯雷达"));
        assertTrue(drawn.contains("█"));
        assertTrue(drawn.contains("▀"));
        assertTrue(drawn.contains("/crawl"));
        assertTrue(drawn.contains("2 源已启用 · 27 篇"));
        assertTrue(drawn.contains("技巧"));
        assertFalse(drawn.contains("\u001B"));

        List<String> colored = WelcomeCard.render(
                WelcomeCard.PIXELS.length - 1,
                "1.0.0",
                "config/sources.json",
                "data/news-radar.db",
                2,
                27,
                true
        );
        int coloredWidth = DisplayWidth.width(colored.get(0));
        for (String line : colored) {
            assertEquals(coloredWidth, DisplayWidth.width(line), line);
        }
        String coloredText = String.join("\n", colored);
        assertTrue(coloredText.contains("255;245;248"));
        assertTrue(coloredText.contains("255;216;102"));
        assertTrue(coloredText.contains("255;135;175"));
    }

    @Test
    void promptCursorSitsOnThePromptLineNotTheStatusBar() {
        assertEquals(2, Console.linesAbovePrompt("2 源已启用 · 0 篇文章 · /help 命令", 104));
        assertEquals(1, Console.linesBelowStatus("2 源已启用 · 0 篇文章 · /help 命令", "/help", 104));
        assertEquals(3, Console.linesAbovePrompt("源".repeat(60), 104));
        assertEquals(0, Console.linesBelowStatus("2 源已启用", "x".repeat(200), 104));

        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        Console console = new Console(
                new PrintStream(stdout, true, StandardCharsets.UTF_8),
                new PrintStream(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8),
                false,
                true
        );
        console.inputArea("2 源已启用 · 0 篇文章 · /help 命令");
        String drawn = stdout.toString(StandardCharsets.UTF_8);
        assertTrue(drawn.contains("\u001B[2A\u001B[3G"), drawn);
        assertFalse(drawn.contains("\u001B[1A"), drawn);

        stdout.reset();
        console.finishInput("/help");
        assertEquals("\n", stdout.toString(StandardCharsets.UTF_8));
    }

    @Test
    void wrappingKeepsClosingPunctuationWithThePreviousCharacter() {
        List<String> lines = DisplayWidth.wrap("甲乙丙。丁戊，", 6);
        assertEquals("甲乙丙。丁戊，", String.join("", lines));
        for (String line : lines) {
            assertTrue(DisplayWidth.width(line) <= 6, line);
            assertFalse(line.startsWith("。"), line);
            assertFalse(line.startsWith("，"), line);
            assertFalse(line.startsWith("、"), line);
        }

        List<String> quoted = DisplayWidth.wrap("通知内容结束。”", 8);
        assertFalse(String.join("\n", quoted).contains("\n”"));
        assertFalse(String.join("\n", quoted).contains("\n。"));
        for (String line : DisplayWidth.wrap("甲乙丙、丁戊，", 6)) {
            assertTrue(DisplayWidth.width(line) <= 6, line);
            assertFalse(line.startsWith("、"), line);
            assertFalse(line.startsWith("，"), line);
        }
    }

    @Test
    void showCalloutKeepsTheBarAndPunctuationTogether() {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        Console console = new Console(
                new PrintStream(stdout, true, StandardCharsets.UTF_8),
                new PrintStream(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8),
                false,
                false
        );
        String body = "甲".repeat(40) + "，" + "乙".repeat(8) + "、" + "丙".repeat(8) + "。";
        console.article(new Article(
                1,
                "https://example.com/a",
                "标题",
                "demo",
                "示例",
                LocalDate.of(2024, 1, 1),
                Instant.EPOCH,
                "短摘要，不换行。",
                body
        ), List.of());
        boolean inBody = false;
        for (String line : stdout.toString(StandardCharsets.UTF_8).split("\n", -1)) {
            if (line.contains("正文")) {
                inBody = true;
                assertTrue(line.startsWith("▎ "), line);
                continue;
            }
            if (!inBody || line.isBlank()) {
                continue;
            }
            if (line.contains("/list")) {
                break;
            }
            assertTrue(line.startsWith("▎ "), line);
            String content = line.substring("▎ ".length());
            assertFalse(content.startsWith("，"), line);
            assertFalse(content.startsWith("、"), line);
            assertFalse(content.startsWith("。"), line);
        }
    }

    @Test
    void highlightsMatchedKeywordsWithoutChangingWidth() {
        String highlighted = Highlighter.highlight("关于奖学金的通知", List.of("奖学金"), "\u001B[33m", "\u001B[0m");
        assertTrue(highlighted.contains("\u001B[33m奖学金\u001B[0m"));
        assertEquals(DisplayWidth.width("关于奖学金的通知"), DisplayWidth.width(highlighted));
    }

    @Test
    void panelsSectionsAndLinksKeepDisplayWidth() {
        List<String> panel = Widgets.panel("概览", List.of("文章  1", "订阅  0"), false);
        int width = DisplayWidth.width(panel.get(0));
        for (String line : panel) {
            assertEquals(width, DisplayWidth.width(line), line);
        }
        assertTrue(panel.get(0).startsWith("╭"));
        assertTrue(panel.get(panel.size() - 1).startsWith("╰"));

        String section = Widgets.section("资讯归档", "共 2 篇", 40, false);
        assertTrue(section.contains("◈ 资讯归档"));
        assertTrue(section.contains("共 2 篇"));
        assertTrue(DisplayWidth.width(section) <= 40);

        String linked = Widgets.hyperlink("https://example.com/a", true);
        assertEquals(DisplayWidth.width("https://example.com/a"), DisplayWidth.width(linked));
        assertTrue(linked.contains("https://example.com/a"));
        assertEquals("https://example.com/a", Widgets.hyperlink("https://example.com/a", false));

        String meter = Widgets.meter(3, 6, false);
        assertTrue(meter.contains("█"));
        assertTrue(meter.contains("░"));
    }

    @Test
    void slashCompletionOffersCommandsAndSourceIds() {
        assertTrue(Suggestions.complete("/he", List.of()).contains("/help"));
        assertTrue(Suggestions.complete("/sources ", List.of("hue-news")).contains("enable"));
        assertTrue(Suggestions.complete("/sources enable ", List.of("hue-news")).contains("hue-news"));
        assertTrue(Suggestions.complete("/crawl h", List.of("hue-news", "bbc-news")).contains("hue-news"));
        assertFalse(Suggestions.complete("/crawl h", List.of("hue-news")).contains("bbc-news"));
        assertTrue(Suggestions.complete("奖学金", List.of("hue-news")).isEmpty());
    }
}
