package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.cli.theme.Palette;
import dev.pawvelle.newsradar.util.DisplayWidth;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 半块像素小猫。每一行终端字用上下两像素叠成，耳朵、眼睛、爪子和右侧卷尾都在格子里。
 */
final class WelcomeCard {
    static final int MASCOT_WIDTH = 16;
    static final int INTRO_FRAMES = 13;
    private static final int LEFT = 26;
    private static final int STAGE = 10;
    private static final String GHOST = "\u001B[38;2;63;63;70m";
    private static final String BELL_FLASH = "255;243;176";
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

    /** 睁眼、眨眼甩尾、再停在睁眼。开场动画在这三帧上做位移，不改像素。 */
    static final String[][] PIXELS = {FRAME_A, FRAME_B, FRAME_A};

    private static final Beat[] BEATS = {
            new Beat(0, false, false, 4, 0, false),
            new Beat(0, false, false, 10, 1, false),
            new Beat(0, false, false, 16, 2, true),
            new Beat(0, false, false, 24, 3, false),
            new Beat(1, false, false, -1, 4, false),
            new Beat(1, false, false, -1, 4, false),
            new Beat(2, false, false, -1, 4, true),
            new Beat(2, false, false, -1, 4, true),
            new Beat(0, false, false, -1, 4, false),
            new Beat(0, true, false, -1, 4, false),
            new Beat(0, true, true, -1, 4, false),
            new Beat(0, false, false, -1, 4, false),
            new Beat(0, false, false, -1, 4, false)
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
        return compose(pixels, 0, false, -1, 4, false,
                version, config, database, enabled, articles, subscriptions, lastCrawl, color);
    }

    static List<String> intro(int tick,
                              String version,
                              String config,
                              String database,
                              int enabled,
                              int articles,
                              int subscriptions,
                              String lastCrawl,
                              boolean color) {
        Beat beat = BEATS[Math.floorMod(tick, BEATS.length)];
        if (!color) {
            return render(PIXELS.length - 1, version, config, database, enabled, articles,
                    subscriptions, lastCrawl, false);
        }
        return compose(beat.blink() ? FRAME_B : FRAME_A, beat.shift(), beat.flash(), beat.sweep(), beat.reveal(),
                beat.spark(), version, config, database, enabled, articles, subscriptions, lastCrawl, true);
    }

    private static List<String> compose(String[] pixels,
                                        int shift,
                                        boolean flash,
                                        int sweep,
                                        int reveal,
                                        boolean spark,
                                        String version,
                                        String config,
                                        String database,
                                        int enabled,
                                        int articles,
                                        int subscriptions,
                                        String lastCrawl,
                                        boolean color) {
        String[] stage = new String[STAGE];
        Arrays.fill(stage, "");
        boolean hop = shift >= 2;
        if (hop) {
            List<String> jumped = hopRaster(pixels, color, flash);
            for (int index = 0; index < jumped.size() && index < STAGE; index++) {
                stage[index] = center(jumped.get(index), LEFT);
            }
            if (!stage[0].isEmpty()) {
                stage[0] = beside(stage[0], spark ? "✦" : "·", spark ? "✧" : "·", color);
            }
        } else {
            List<String> cat = raster(pixels, color, flash);
            int top = shift <= 0 ? 1 : 2;
            if (top + cat.size() > STAGE) {
                top = STAGE - cat.size();
            }
            for (int index = 0; index < cat.size(); index++) {
                stage[top + index] = center(cat.get(index), LEFT);
            }
            stage[0] = center(paint("资讯雷达", Style.BLUSH, color), LEFT);
        }

        List<String> left = new ArrayList<>();
        left.addAll(List.of(stage));
        left.add(center(paint(clip(config, LEFT - 4), Style.DIM, color), LEFT));
        left.add(center(paint(clip(database, LEFT - 4), Style.DIM, color), LEFT));

        String crawl = lastCrawl == null || lastCrawl.isBlank() ? "还没有" : lastCrawl;
        List<String> right = List.of(
                rightText("开始", true, reveal, 0, color),
                rightText("/crawl    抓取已启用来源", false, reveal, 0, color),
                rightText("关键词    直接搜索归档", false, reveal, 0, color),
                rightText("/help     查看全部命令", false, reveal, 0, color),
                "",
                rightText("状态", true, reveal, 1, color),
                rightText(enabled + " 源已启用 · " + articles + " 篇", false, reveal, 1, color),
                rightText(subscriptions + " 个订阅 · 最近 " + crawl, false, reveal, 1, color),
                "",
                rightText("技巧", true, reveal, 2, color),
                rightText("输入编号即可阅读", false, reveal, 2, color),
                rightText("Ctrl+D 退出", false, reveal, 2, color)
        );

        int rows = Math.max(left.size(), right.size());
        while (left.size() < rows) {
            left.add("");
        }
        String title = "─── News Radar · 资讯雷达 v" + version + " ";
        int inner = Math.max(LEFT + 3 + 28, DisplayWidth.width(title) + 3);
        int rightWidth = inner - LEFT - 3;
        List<String> lines = new ArrayList<>();
        lines.add(top(inner, version, color, sweep, spark));
        for (int index = 0; index < rows; index++) {
            String rightCell = index < right.size() ? right.get(index) : "";
            lines.add(paint("│", Style.DIM, color)
                    + DisplayWidth.padRight(left.get(index), LEFT)
                    + paint(" │ ", Style.DIM, color)
                    + DisplayWidth.padRight(rightCell, rightWidth)
                    + paint("│", Style.DIM, color));
        }
        lines.add(paint("╰" + "─".repeat(inner) + "╯", Style.DIM, color));
        return List.copyOf(lines);
    }

    static List<String> raster(String[] pixels, boolean color) {
        return raster(pixels, color, false);
    }

    private static List<String> raster(String[] pixels, boolean color, boolean flash) {
        List<String> lines = new ArrayList<>();
        for (int row = 0; row < pixels.length; row += 2) {
            String upper = pixels[row];
            String lower = row + 1 < pixels.length ? pixels[row + 1] : ".".repeat(upper.length());
            StringBuilder line = new StringBuilder();
            for (int column = 0; column < upper.length(); column++) {
                char below = column < lower.length() ? lower.charAt(column) : '.';
                line.append(cell(upper.charAt(column), below, color, flash));
            }
            lines.add(line.toString());
        }
        return lines;
    }

    private static List<String> hopRaster(String[] pixels, boolean color, boolean flash) {
        String[] raised = new String[pixels.length + 1];
        raised[0] = ".".repeat(pixels[0].length());
        System.arraycopy(pixels, 0, raised, 1, pixels.length);
        return raster(raised, color, flash);
    }

    private static String cell(char upper, char lower, boolean color, boolean flash) {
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
            if (rgb(upper, flash).equals(rgb(lower, flash))) {
                return "\u001B[38;2;" + rgb(upper, flash) + "m█\u001B[0m";
            }
            return "\u001B[38;2;" + rgb(upper, flash) + ";48;2;" + rgb(lower, flash) + "m▀\u001B[0m";
        }
        if (upperInk) {
            return "\u001B[38;2;" + rgb(upper, flash) + "m▀\u001B[0m";
        }
        return "\u001B[38;2;" + rgb(lower, flash) + "m▄\u001B[0m";
    }

    private static String rgb(char pixel, boolean flash) {
        if (flash && pixel == 'G') {
            return BELL_FLASH;
        }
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

    private static String top(int inner, String version, boolean color, int sweep, boolean spark) {
        String prefix = "─── ";
        String news = "News";
        String radar = " Radar";
        String mark = " · 资讯雷达";
        String suffix = " v" + version + " ";
        int used = DisplayWidth.width(prefix) + DisplayWidth.width(news) + DisplayWidth.width(radar)
                + DisplayWidth.width(mark) + DisplayWidth.width(suffix);
        int rest = Math.max(1, inner - used);
        if (!color || sweep < 0) {
            return paint("╭", Style.DIM, color)
                    + paint(prefix, Style.DIM, color)
                    + paint(news, color ? Style.ACCENT : Style.PLAIN, color)
                    + paint(radar, color ? Style.BLUSH : Style.PLAIN, color)
                    + paint(mark, color ? Style.BLUSH : Style.PLAIN, color)
                    + paint(suffix + "─".repeat(rest), Style.DIM, color)
                    + paint("╮", Style.DIM, color);
        }
        String plain = "╭" + prefix + news + radar + mark + suffix + "─".repeat(rest) + "╮";
        StringBuilder painted = new StringBuilder();
        int column = 0;
        boolean starred = false;
        for (int index = 0; index < plain.length(); ) {
            int point = plain.codePointAt(index);
            int width = DisplayWidth.widthOf(point);
            boolean hot = column >= sweep && column < sweep + 6;
            boolean trail = column >= sweep - 4 && column < sweep;
            int shown = point;
            if (!starred && hot && (point == '─' || point == ' ')) {
                shown = spark ? '✻' : '✦';
                starred = true;
            }
            String open = hot ? Palette.CREAM : trail ? Palette.ROSE : Palette.SLATE;
            painted.append(open).appendCodePoint(shown).append(Palette.RESET);
            column += width;
            index += Character.charCount(point);
        }
        return painted.toString();
    }

    private static String beside(String centeredArt, String leftMark, String rightMark, boolean color) {
        int pad = (LEFT - MASCOT_WIDTH) / 2;
        if (pad < 1) {
            return centeredArt;
        }
        String core = take(centeredArt, pad, MASCOT_WIDTH);
        String left = paint(leftMark, Style.ACCENT, color);
        String right = paint(rightMark, Style.BLUSH, color);
        return " ".repeat(pad - 1) + left + core + right + " ".repeat(LEFT - MASCOT_WIDTH - pad - 1);
    }

    private static String take(String text, int skipWidth, int keepWidth) {
        int seen = 0;
        int start = 0;
        while (start < text.length() && seen < skipWidth) {
            int skipped = DisplayWidth.skipEscape(text, start);
            if (skipped != start) {
                start = skipped;
                continue;
            }
            int point = text.codePointAt(start);
            seen += DisplayWidth.widthOf(point);
            start += Character.charCount(point);
        }
        int end = start;
        int kept = 0;
        while (end < text.length() && kept < keepWidth) {
            int skipped = DisplayWidth.skipEscape(text, end);
            if (skipped != end) {
                end = skipped;
                continue;
            }
            int point = text.codePointAt(end);
            kept += DisplayWidth.widthOf(point);
            end += Character.charCount(point);
        }
        return text.substring(start, end);
    }

    private static String center(String text, int width) {
        int gap = width - DisplayWidth.width(text);
        if (gap <= 0) {
            return text;
        }
        int left = gap / 2;
        return " ".repeat(left) + text + " ".repeat(gap - left);
    }

    private static String rightText(String text, boolean heading, int reveal, int group, boolean color) {
        if (!color || text.isEmpty()) {
            return text;
        }
        int light = reveal - group;
        if (light >= 2) {
            return heading ? text : paint(text, Style.DIM, true);
        }
        if (light == 1) {
            return paint(text, Style.DIM, true);
        }
        return GHOST + text + Palette.RESET;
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

    private record Beat(int shift, boolean blink, boolean flash, int sweep, int reveal, boolean spark) {
    }
}
