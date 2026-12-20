package dev.pawvelle.newsradar.cli.theme;

/**
 * 玫瑰粉界面色板。有颜色时用 24 位真彩色，否则原样返回文字。
 */
public final class Palette {
    public static final String ROSE = paint(255, 135, 175);
    public static final String BLUSH = paint(255, 175, 215);
    public static final String CREAM = paint(255, 245, 248);
    public static final String SLATE = paint(113, 113, 122);
    public static final String MINT = paint(110, 231, 183);
    public static final String CORAL = paint(251, 113, 133);
    public static final String LAVENDER = paint(196, 181, 253);
    public static final String GOLD = paint(255, 216, 102);
    public static final String RESET = "\u001B[0m";
    public static final String BOLD = "\u001B[1m";

    private Palette() {
    }

    public static String rose(String text, boolean color) {
        return dye(text, ROSE, color);
    }

    public static String blush(String text, boolean color) {
        return dye(text, BLUSH, color);
    }

    public static String cream(String text, boolean color) {
        return dye(text, CREAM, color);
    }

    public static String slate(String text, boolean color) {
        return dye(text, SLATE, color);
    }

    public static String mint(String text, boolean color) {
        return dye(text, MINT, color);
    }

    public static String coral(String text, boolean color) {
        return dye(text, CORAL, color);
    }

    public static String lavender(String text, boolean color) {
        return dye(text, LAVENDER, color);
    }

    public static String gold(String text, boolean color) {
        return dye(text, GOLD, color);
    }

    public static String bold(String text, boolean color) {
        if (!color || text == null || text.isEmpty()) {
            return text == null ? "" : text;
        }
        return BOLD + text + RESET;
    }

    private static String dye(String text, String open, boolean color) {
        if (!color || text == null || text.isEmpty()) {
            return text == null ? "" : text;
        }
        return open + text + RESET;
    }

    private static String paint(int red, int green, int blue) {
        return "\u001B[38;2;" + red + ";" + green + ";" + blue + "m";
    }
}
