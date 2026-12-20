package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.cli.theme.Palette;
import dev.pawvelle.newsradar.util.DisplayWidth;

import java.util.ArrayList;
import java.util.List;

/**
 * 半块像素小猫。每一行终端字用上下两像素叠成，耳朵、眼睛、爪子和右侧卷尾都在格子里。
 */
final class WelcomeCard {
    static final int MASCOT_WIDTH = 16;
    private static final int LEFT = 26;
    static final String ROSE = Palette.ROSE;
    static final String BLUSH = Palette.BLUSH;
    static final String GRAY = Palette.SLATE;

    private static final String[] FRAME_A = {
            "..OO.......OO...",
            ".OWWO.....OWWO..",
            ".OWPWO...OWPWO..",
            ".OWWWOOOOOWWWO..",
            ".OWWWWWWWWWWWO..",
            "OWWWHEWWWHEWWWO.",
            "OWWWEEWWWEEWWWO.",
            "OWWBWWWPWWWBWWO.",
            ".OWWWWWWWWWWWO..",
            "..OOOPPGPPPOO...",
            "..OWWWWWWWWWO..O",
            ".OWWWWWWWWWWWOO.",
            ".OWWWSWWWSWWWO..",
            "..OWWWWWWWWWOO..",
            "...OWWO.OWWO....",
            "....OO...OO....."
    };

    private static final String[] FRAME_B = {
            "..OO.......OO...",
            ".OWWO.....OWWO..",
            ".OWPWO...OWPWO..",
            ".OWWWOOOOOWWWO..",
            ".OWWWWWWWWWWWO..",
            "OWWWWWWWWWWWWWO.",
            "OWWWEEWWWEEWWWO.",
            "OWWBWWWPWWWBWWO.",
            ".OWWWWWWWWWWWO..",
            "..OOOPPGPPPOO..O",
            "..OWWWWWWWWWWO.O",
            ".OWWWWWWWWWWWOO.",
            ".OWWWSWWWSWWWO..",
            "..OWWWWWWWWWOO..",
            "...OWWO.OWWO....",
            "....OO...OO....."
    };

    /** 睁眼、眨眼甩尾、再停在睁眼。 */
    static final String[][] PIXELS = {FRAME_A, FRAME_B, FRAME_A};

    private WelcomeCard() {
    }

    static List<String> render(int frame,
                               String version,
                               String config,
                               String database,
                               int enabled,
                               int articles,
                               boolean color) {
        return render(frame, version, config, database, enabled, articles, 0, "还没有", color);
    }

    static List<String> render(int frame,
                               String version,
                               String config,
                               String database,
                               int enabled,
                               int articles,
                               int subscriptions,
                               String lastCrawl,
                               boolean color) {
        String[] pixels = PIXELS[Math.floorMod(frame, PIXELS.length)];
        List<String> mascot = raster(pixels, color);
        List<String> left = new ArrayList<>();
        left.add(paint(" 资讯雷达", color ? Style.BLUSH : Style.PLAIN, color));
        left.addAll(mascot);
        left.add("");
        left.add(paint(" " + clip(config, LEFT - 3), Style.DIM, color));
        left.add(paint(" " + clip(database, LEFT - 3), Style.DIM, color));

        List<String> right = new ArrayList<>();
        right.add(paint("开始", Style.PLAIN, color));
        right.add(paint("/crawl    抓取已启用来源", Style.DIM, color));
        right.add(paint("关键词    直接搜索归档", Style.DIM, color));
        right.add(paint("/show     打开一篇正文", Style.DIM, color));
        right.add(paint("/help     查看全部命令", Style.DIM, color));
        right.add("");
        right.add(paint("状态", Style.PLAIN, color));
        right.add(paint(enabled + " 源已启用 · " + articles + " 篇", Style.DIM, color));
        right.add(paint(subscriptions + " 个订阅", Style.DIM, color));
        right.add(paint("最近  " + (lastCrawl == null || lastCrawl.isBlank() ? "还没有" : lastCrawl), Style.DIM, color));
        right.add(paint("技巧", Style.PLAIN, color));
        right.add(paint("输入编号即可阅读", Style.DIM, color));
        right.add(paint("Ctrl+D 退出", Style.DIM, color));

        int rows = Math.max(left.size(), right.size());
        while (left.size() < rows) {
            left.add("");
        }
        while (right.size() < rows) {
            right.add("");
        }

        String title = "─── News Radar · 资讯雷达 v" + version + " ";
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

    static List<String> raster(String[] pixels, boolean color) {
        List<String> lines = new ArrayList<>();
        for (int row = 0; row < pixels.length; row += 2) {
            String upper = pixels[row];
            String lower = pixels[row + 1];
            StringBuilder line = new StringBuilder();
            for (int column = 0; column < upper.length(); column++) {
                line.append(cell(upper.charAt(column), lower.charAt(column), color));
            }
            lines.add(line.toString());
        }
        return lines;
    }

    private static String cell(char upper, char lower, boolean color) {
        boolean upperInk = upper != '.';
        boolean lowerInk = lower != '.';
        if (!color) {
            if (upperInk && lowerInk) {
                return "█";
            }
            if (upperInk) {
                return "▀";
            }
            if (lowerInk) {
                return "▄";
            }
            return " ";
        }
        if (!upperInk && !lowerInk) {
            return " ";
        }
        if (upperInk && lowerInk) {
            if (rgb(upper).equals(rgb(lower))) {
                return "\u001B[38;2;" + rgb(upper) + "m█\u001B[0m";
            }
            return "\u001B[38;2;" + rgb(upper) + ";48;2;" + rgb(lower) + "m▀\u001B[0m";
        }
        if (upperInk) {
            return "\u001B[38;2;" + rgb(upper) + "m▀\u001B[0m";
        }
        return "\u001B[38;2;" + rgb(lower) + "m▄\u001B[0m";
    }

    private static String rgb(char pixel) {
        return switch (pixel) {
            case 'O' -> "140;107;128";
            case 'W' -> "255;245;248";
            case 'S' -> "243;220;230";
            case 'P' -> "255;135;175";
            case 'B' -> "255;175;215";
            case 'E' -> "35;27;43";
            case 'H' -> "255;255;255";
            case 'G' -> "255;216;102";
            default -> "255;245;248";
        };
    }

    private static String top(int inner, String version, boolean color) {
        String prefix = "─── ";
        String news = "News";
        String radar = " Radar";
        String mark = " · 资讯雷达";
        String suffix = " v" + version + " ";
        int used = DisplayWidth.width(prefix) + DisplayWidth.width(news) + DisplayWidth.width(radar)
                + DisplayWidth.width(mark) + DisplayWidth.width(suffix);
        int rest = Math.max(1, inner - used);
        return paint("╭", Style.DIM, color)
                + paint(prefix, Style.DIM, color)
                + paint(news, color ? Style.ACCENT : Style.PLAIN, color)
                + paint(radar, color ? Style.BLUSH : Style.PLAIN, color)
                + paint(mark, color ? Style.BLUSH : Style.PLAIN, color)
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
            case ACCENT -> ROSE;
            case BLUSH -> BLUSH;
            case DIM -> GRAY;
            case PLAIN -> "";
        };
        return open + text + "\u001B[0m";
    }

    private enum Style {
        PLAIN,
        ACCENT,
        BLUSH,
        DIM
    }
}
