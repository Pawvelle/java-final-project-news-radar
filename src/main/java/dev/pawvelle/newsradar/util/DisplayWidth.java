package dev.pawvelle.newsradar.util;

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
            if (text.charAt(index) == '\u001B' && index + 1 < text.length() && text.charAt(index + 1) == '[') {
                index += 2;
                while (index < text.length() && text.charAt(index) != 'm') {
                    index++;
                }
                if (index < text.length()) {
                    index++;
                }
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
