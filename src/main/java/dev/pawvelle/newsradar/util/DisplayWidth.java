package dev.pawvelle.newsradar.util;

import java.util.ArrayList;
import java.util.List;

/**
 * 按终端显示宽度计算字符串，中日韩宽字符计为 2。忽略 ANSI 颜色序列。
 */
public final class DisplayWidth {
    private DisplayWidth() {
    }

    public static int width(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int width = 0;
        for (int index = 0; index < text.length(); ) {
            int skipped = skipEscape(text, index);
            if (skipped != index) {
                index = skipped;
                continue;
            }
            int codePoint = text.codePointAt(index);
            width += widthOf(codePoint);
            index += Character.charCount(codePoint);
        }
        return width;
    }

    public static int widthOf(int codePoint) {
        if (codePoint == 0 || codePoint == 0x00AD) {
            return 0;
        }
        if (codePoint < 32 || (codePoint >= 0x7F && codePoint < 0xA0)) {
            return 0;
        }
        int type = Character.getType(codePoint);
        if (type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK) {
            return 0;
        }
        if (isWide(codePoint)) {
            return 2;
        }
        return 1;
    }

    public static String padRight(String text, int width) {
        String value = text == null ? "" : text;
        int spaces = Math.max(0, width - width(value));
        return value + " ".repeat(spaces);
    }

    public static String padLeft(String text, int width) {
        String value = text == null ? "" : text;
        int spaces = Math.max(0, width - width(value));
        return " ".repeat(spaces) + value;
    }

    public static List<String> wrap(String text, int width) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }
        if (width <= 0) {
            return List.of(text);
        }
        List<String> lines = new ArrayList<>();
        int index = 0;
        while (index < text.length()) {
            if (text.charAt(index) == '\n') {
                lines.add("");
                index++;
                continue;
            }
            int start = index;
            int used = 0;
            while (index < text.length() && text.charAt(index) != '\n') {
                int skipped = skipEscape(text, index);
                if (skipped != index) {
                    index = skipped;
                    continue;
                }
                int codePoint = text.codePointAt(index);
                int codeWidth = widthOf(codePoint);
                if (used > 0 && used + codeWidth > width) {
                    break;
                }
                used += codeWidth;
                index += Character.charCount(codePoint);
            }
            if (index < text.length() && text.charAt(index) != '\n' && isTrailingPunctuation(text.codePointAt(index))) {
                int pulled = retreatOneCluster(text, start, index);
                if (pulled > start) {
                    index = pulled;
                }
            }
            lines.add(text.substring(start, index));
            if (index < text.length() && text.charAt(index) == '\n') {
                index++;
            }
        }
        return lines;
    }

    public static String truncate(String text, int width) {
        String value = text == null ? "" : text;
        if (width <= 0) {
            return "";
        }
        if (width(value) <= width) {
            return value;
        }
        int budget = width < 3 ? width : width - 3;
        StringBuilder builder = new StringBuilder();
        int used = 0;
        for (int index = 0; index < value.length(); ) {
            int codePoint = value.codePointAt(index);
            int codeWidth = widthOf(codePoint);
            if (used + codeWidth > budget) {
                break;
            }
            builder.appendCodePoint(codePoint);
            used += codeWidth;
            index += Character.charCount(codePoint);
        }
        if (width < 3) {
            return builder.toString();
        }
        return builder + "...";
    }

    private static int retreatOneCluster(String text, int start, int end) {
        int lastGlyph = -1;
        int cursor = start;
        while (cursor < end) {
            int skipped = skipEscape(text, cursor);
            if (skipped != cursor) {
                cursor = skipped;
                continue;
            }
            lastGlyph = cursor;
            cursor += Character.charCount(text.codePointAt(cursor));
        }
        if (lastGlyph <= start) {
            return end;
        }
        return lastGlyph;
    }

    private static boolean isTrailingPunctuation(int codePoint) {
        return "。，、；：）》」』】”’！？".indexOf(codePoint) >= 0
                || codePoint == '，'
                || codePoint == 0xFF0C
                || codePoint == 0xFF1B
                || codePoint == 0xFF1A
                || codePoint == 0xFF09
                || codePoint == 0x201D
                || codePoint == 0x2019
                || codePoint == 0x3002
                || codePoint == 0x3001
                || codePoint == 0x300B
                || codePoint == 0x300D
                || codePoint == 0x300F
                || codePoint == 0x3011;
    }

    public static int skipEscape(String text, int index) {
        if (index >= text.length() || text.charAt(index) != '\u001B' || index + 1 >= text.length()) {
            return index;
        }
        char kind = text.charAt(index + 1);
        if (kind == '[') {
            int cursor = index + 2;
            while (cursor < text.length() && text.charAt(cursor) != 'm') {
                cursor++;
            }
            return cursor < text.length() ? cursor + 1 : cursor;
        }
        if (kind == ']') {
            int cursor = index + 2;
            while (cursor < text.length()) {
                if (text.charAt(cursor) == '\u0007') {
                    return cursor + 1;
                }
                if (text.charAt(cursor) == '\u001B' && cursor + 1 < text.length() && text.charAt(cursor + 1) == '\\') {
                    return cursor + 2;
                }
                cursor++;
            }
            return cursor;
        }
        return index;
    }

    private static boolean isWide(int codePoint) {
        return (codePoint >= 0x1100 && codePoint <= 0x115F)
                || (codePoint >= 0x2329 && codePoint <= 0x232A)
                || (codePoint >= 0x2E80 && codePoint <= 0xA4CF)
                || (codePoint >= 0xAC00 && codePoint <= 0xD7A3)
                || (codePoint >= 0xF900 && codePoint <= 0xFAFF)
                || (codePoint >= 0xFE10 && codePoint <= 0xFE19)
                || (codePoint >= 0xFE30 && codePoint <= 0xFE6F)
                || (codePoint >= 0xFF00 && codePoint <= 0xFF60)
                || (codePoint >= 0xFFE0 && codePoint <= 0xFFE6)
                || (codePoint >= 0x1F300 && codePoint <= 0x1F64F)
                || (codePoint >= 0x1F900 && codePoint <= 0x1F9FF)
                || (codePoint >= 0x20000 && codePoint <= 0x3FFFD);
    }
}
