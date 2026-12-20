package dev.pawvelle.newsradar;

/**
 * 把异常收成一行可展示的原因。
 */
public final class Messages {
    private Messages() {
    }

    public static String of(Throwable error) {
        Throwable current = error == null ? new IllegalStateException() : error;
        String message = current.getMessage();
        while ((message == null || message.isBlank()) && current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
            message = current.getMessage();
        }
        if (message == null || message.isBlank()) {
            message = current.getClass().getSimpleName();
        }
        int newline = message.indexOf('\n');
        if (newline >= 0) {
            message = message.substring(0, newline);
        }
        return message.trim();
    }
}
