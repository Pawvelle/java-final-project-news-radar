package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.util.DisplayWidth;

import java.util.ArrayList;
import java.util.List;

/**
 * 启动欢迎卡片。人偶用半块字符拼成一只小型雷达，和旧的字符猫不是同一套图形。
 */
final class WelcomeCard {
    static final int MASCOT_WIDTH = 11;
    private static final int LEFT = 26;

    static final String[][] FRAMES = {
            {
                    "     ▄     ",
                    "  ▐▛███▜▌  ",
                    "   ▘▄▄▄▝   "
            },
            {
                    "   ▄▀▄     ",
                    " ▐▛█▀▀█▜▌  ",
                    "  ▝▀▄▄▄▀▘  "
            },
            {
                    "   ▄▀▄     ",
                    " ▐▛█  █▜▌  ",
                    "  ▝▀███▀▘  "
            }
    };

    private WelcomeCard() {
    }

    static List<String> render(int frame,
                               String version,
                               String config,
                               String database,
                               int enabled,
                               int articles,
                               boolean color) {
        String[] mascot = FRAMES[Math.floorMod(frame, FRAMES.length)];
        List<String> left = new ArrayList<>();
        left.add(paint(" 资讯雷达", color ? Style.ACCENT : Style.PLAIN, color));
        for (String line : mascot) {
            left.add(paint(line, color ? Style.ACCENT : Style.PLAIN, color));
        }
        left.add("");
        left.add(paint(" " + clip(config, LEFT - 3), Style.DIM, color));
        left.add(paint(" " + clip(database, LEFT - 3), Style.DIM, color));

        List<String> right = new ArrayList<>();
        right.add(paint("开始", Style.PLAIN, color));
        right.add(paint("/crawl    抓取已启用来源", Style.DIM, color));
        right.add(paint("关键词    直接搜索归档", Style.DIM, color));
        right.add(paint("/help     查看全部命令", Style.DIM, color));
        right.add("");
        right.add(paint("状态", Style.PLAIN, color));
        right.add(paint(enabled + " 个来源已启用", Style.DIM, color));
        right.add(paint(articles + " 篇文章", Style.DIM, color));

        int rows = Math.max(left.size(), right.size());
        while (left.size() < rows) {
            left.add("");
        }
        while (right.size() < rows) {
            right.add("");
        }

        String title = "─── News Radar v" + version + " ";
        int inner = Math.max(LEFT + 3 + 28, DisplayWidth.width(title) + 3);
        int rightWidth = inner - LEFT - 3;
        List<String> lines = new ArrayList<>();
        lines.add(top(inner, version, color));
        lines.add(rule(inner, color));
        for (int index = 0; index < rows; index++) {
            String leftCell = DisplayWidth.padRight(left.get(index), LEFT);
            String rightCell = DisplayWidth.padRight(right.get(index), rightWidth);
            lines.add(paint("│", Style.DIM, color) + leftCell + paint(" │ ", Style.DIM, color) + rightCell
                    + paint("│", Style.DIM, color));
        }
        lines.add(paint("╰" + "─".repeat(inner) + "╯", Style.DIM, color));
        return List.copyOf(lines);
    }

    private static String top(int inner, String version, boolean color) {
        String prefix = "─── ";
        String name = "News Radar";
        String suffix = " v" + version + " ";
        int used = DisplayWidth.width(prefix) + DisplayWidth.width(name) + DisplayWidth.width(suffix);
        int rest = Math.max(1, inner - used);
        return paint("╭", Style.DIM, color)
                + paint(prefix, Style.DIM, color)
                + paint(name, color ? Style.ACCENT : Style.PLAIN, color)
                + paint(suffix + "─".repeat(rest), Style.DIM, color)
                + paint("╮", Style.DIM, color);
    }

    private static String rule(int inner, boolean color) {
        return paint("│" + " ".repeat(inner) + "│", Style.DIM, color);
    }

    private static String clip(String text, int width) {
        String value = text == null || text.isBlank() ? "—" : text;
        return DisplayWidth.truncate(value, width);
    }

    private static String paint(String text, Style style, boolean color) {
        if (!color || style == Style.PLAIN || text.isEmpty()) {
            return text;
        }
        String open = switch (style) {
            case ACCENT -> "\u001B[38;5;173m";
            case DIM -> "\u001B[90m";
            case PLAIN -> "";
        };
        return open + text + "\u001B[0m";
    }

    private enum Style {
        PLAIN,
        ACCENT,
        DIM
    }
}
