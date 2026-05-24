package ui;

/**
 * 终端 ANSI 样式工具类，统一封装颜色和重置逻辑。
 */
public final class TerminalStyle {
    public static final String RESET = "\033[0m";
    public static final String BOLD = "\033[1m";
    public static final String DIM = "\033[2m";

    public static final String RED = "\033[31m";
    public static final String GREEN = "\033[32m";
    public static final String YELLOW = "\033[33m";
    public static final String CYAN = "\033[36m";
    public static final String BRIGHT_CYAN = "\033[96m";
    public static final String GRAY = "\033[90m";
    public static final String MAGENTA = "\033[35m";

    private TerminalStyle() {
    }

    /**
     * 成功状态文本。
     */
    public static String success(String text) {
        return color(GREEN, text);
    }

    /**
     * 警告状态文本。
     */
    public static String warning(String text) {
        return color(YELLOW, text);
    }

    /**
     * 错误状态文本。
     */
    public static String error(String text) {
        return color(RED, text);
    }

    /**
     * 信息状态文本。
     */
    public static String info(String text) {
        return color(CYAN, text);
    }

    /**
     * 弱化说明文本。
     */
    public static String muted(String text) {
        return color(GRAY, text);
    }

    /**
     * 高亮重点文本。
     */
    public static String highlight(String text) {
        return color(BOLD + MAGENTA, text);
    }

    private static String color(String ansiCode, String text) {
        return ansiCode + safeText(text) + RESET;
    }

    private static String safeText(String text) {
        return text == null ? "" : text;
    }
}
