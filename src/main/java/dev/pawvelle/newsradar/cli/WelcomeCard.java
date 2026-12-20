package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.util.DisplayWidth;

import java.util.ArrayList;
import java.util.List;

/**
 * 半块像素小猫。每一行终端字用上下两像素叠成，耳朵、眼睛、爪子和右侧卷尾都在格子里。
 */
final class WelcomeCard {
    static final int MASCOT_WIDTH = 14;
    private static final int LEFT = 26;
    static final String ROSE = "\u001B[38;5;211m";
    static final String BLUSH = "\u001B[38;5;218m";
    static final String GRAY = "\u001B[38;5;245m";

    /**
     * 像素：. 空，# 轮廓，f 脸和身体，e 耳内侧，y 眼睛，n 鼻子，c 脸颊。
     * 最后一帧必须睁着眼。
     */
    static final String[][] PIXELS = {
            openEyes("..######...##.", "..........###."),
            blink("..######....##", "............#."),
            openEyes("..######....##", "............#."),
            openEyes("..######...##.", "..........###.")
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

    private static String[] openEyes(String tailUpper, String tailLower) {
        return new String[] {
                "....#....#....",
                "..............",
                "...###..###...",
                "..#eee##eee#..",
                "#ffyyffffyyff#",
                "#fffcfnnfcfff#",
                "#fffffccfffff#",
                ".##ff....ff##.",
                tailUpper,
                tailLower
        };
    }

    private static String[] blink(String tailUpper, String tailLower) {
        String[] frame = openEyes(tailUpper, tailLower);
        frame[4] = "#ffffffffffff#";
        return frame;
    }

    private static String cell(char upper, char lower, boolean color) {
        boolean upperInk = color ? upper != '.' : monoInk(upper);
        boolean lowerInk = color ? lower != '.' : monoInk(lower);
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
            int top = palette(upper);
            int bottom = palette(lower);
            if (top == bottom) {
                return "\u001B[38;5;" + top + "m█\u001B[0m";
            }
            return "\u001B[38;5;" + top + ";48;5;" + bottom + "m▀\u001B[0m";
        }
        if (upperInk) {
            return "\u001B[38;5;" + palette(upper) + "m▀\u001B[0m";
        }
        return "\u001B[38;5;" + palette(lower) + "m▄\u001B[0m";
    }

    private static boolean monoInk(char pixel) {
        return pixel != '.' && pixel != 'y';
    }

    private static int palette(char pixel) {
        return switch (pixel) {
            case '#' -> 168;
            case 'e', 'c' -> 218;
            case 'n' -> 211;
            case 'y' -> 236;
            default -> 223;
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
