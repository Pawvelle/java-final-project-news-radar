package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.util.DisplayWidth;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
    void highlightsMatchedKeywordsWithoutChangingWidth() {
        String highlighted = Highlighter.highlight("关于奖学金的通知", List.of("奖学金"), "\u001B[33m", "\u001B[0m");
        assertTrue(highlighted.contains("\u001B[33m奖学金\u001B[0m"));
        assertEquals(DisplayWidth.width("关于奖学金的通知"), DisplayWidth.width(highlighted));
    }
}
