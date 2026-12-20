package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.util.DisplayWidth;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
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
        for (String[] frame : WelcomeCard.FRAMES) {
            assertEquals(4, frame.length);
            for (String line : frame) {
                assertEquals(WelcomeCard.MASCOT_WIDTH, DisplayWidth.width(line), line);
            }
        }
        List<String> card = WelcomeCard.render(
                WelcomeCard.FRAMES.length - 1,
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
        assertTrue(drawn.contains("▄▀▀▄"));
        assertTrue(drawn.contains("/crawl"));
        assertTrue(drawn.contains("2 个来源已启用"));
        assertFalse(drawn.contains("\u001B"));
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
        assertEquals("甲乙丙。", lines.get(0));
        assertFalse(lines.get(1).startsWith("。"));
        assertFalse(lines.get(1).startsWith("，"));
        assertEquals("甲乙丙。丁戊，", String.join("", lines));

        List<String> quoted = DisplayWidth.wrap("通知内容结束。”", 8);
        assertFalse(String.join("\n", quoted).contains("\n”"));
        assertFalse(String.join("\n", quoted).contains("\n。"));
    }

    @Test
    void highlightsMatchedKeywordsWithoutChangingWidth() {
        String highlighted = Highlighter.highlight("关于奖学金的通知", List.of("奖学金"), "\u001B[33m", "\u001B[0m");
        assertTrue(highlighted.contains("\u001B[33m奖学金\u001B[0m"));
        assertEquals(DisplayWidth.width("关于奖学金的通知"), DisplayWidth.width(highlighted));
    }
}
