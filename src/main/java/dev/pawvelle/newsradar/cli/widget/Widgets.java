package dev.pawvelle.newsradar.cli.widget;

import dev.pawvelle.newsradar.cli.theme.Palette;
import dev.pawvelle.newsradar.util.DisplayWidth;

import java.util.ArrayList;
import java.util.List;

/**
 * 圆角卡片、分节标题、色条和链接。宽度按终端显示列计算。
 */
public final class Widgets {
    private Widgets() {
    }

    public static int innerWidth(String title, List<String> body) {
        List<String> lines = body == null ? List.of() : body;
        int content = 0;
        for (String line : lines) {
            content = Math.max(content, DisplayWidth.width(line));
        }
        String heading = title == null ? "" : title;
        return Math.max(24, Math.max(DisplayWidth.width(heading) + 4, content + 2));
    }

    public static List<String> panel(String title, List<String> body, boolean color) {
        return panel(title, body, color, innerWidth(title, body));
    }

    public static List<String> panel(String title, List<String> body, boolean color, int minInner) {
        List<String> lines = body == null ? List.of() : body;
        int inner = Math.max(minInner, innerWidth(title, lines));
        List<String> rendered = new ArrayList<>();
        String prefix = "─ ";
        String heading = title == null ? "" : title;
        String gap = " ";
        int used = DisplayWidth.width(prefix) + DisplayWidth.width(heading) + DisplayWidth.width(gap);
        int rest = Math.max(1, inner - used);
        rendered.add(Palette.slate("╭", color)
                + Palette.slate(prefix, color)
                + Palette.rose(heading, color)
                + Palette.slate(gap + "─".repeat(rest), color)
                + Palette.slate("╮", color));
        for (String line : lines) {
            rendered.add(Palette.slate("│ ", color)
                    + DisplayWidth.padRight(line, inner - 1)
                    + Palette.slate("│", color));
        }
        rendered.add(Palette.slate("╰" + "─".repeat(inner) + "╯", color));
        return List.copyOf(rendered);
    }

    public static String rule(int width, boolean color) {
        return Palette.slate("─".repeat(Math.max(8, width)), color);
    }

    public static String section(String title, String meta, int width, boolean color) {
        String heading = Palette.rose("◈ ", color) + Palette.cream(title, color);
        String badge = meta == null || meta.isBlank() ? "" : "  " + Palette.slate(meta, color);
        String row = heading + badge;
        int rest = width - DisplayWidth.width(row);
        if (rest > 1) {
            return row + " " + Palette.slate("─".repeat(rest - 1), color);
        }
        return row;
    }

    public static String meter(long count, long max, boolean color) {
        int cells = 12;
        int filled = max <= 0 || count <= 0 ? 0 : Math.max(1, (int) Math.round(count * (double) cells / max));
        filled = Math.min(cells, filled);
        StringBuilder bar = new StringBuilder();
        for (int index = 0; index < cells; index++) {
            if (index < filled - 1) {
                bar.append(Palette.rose("█", color));
            } else if (index == filled - 1) {
                bar.append(Palette.blush("▓", color));
            } else {
                bar.append(Palette.slate("░", color));
            }
        }
        return bar.toString();
    }

    public static String hyperlink(String url, boolean linked) {
        if (url == null || url.isBlank()) {
            return "";
        }
        if (!linked) {
            return url;
        }
        return "\u001B]8;;" + url + "\u0007" + url + "\u001B]8;;\u0007";
    }
}
