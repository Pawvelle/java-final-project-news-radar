package dev.pawvelle.newsradar.cli;

import java.util.List;
import java.util.Locale;

public final class Highlighter {
    private Highlighter() {
    }

    public static String highlight(String text, List<String> keywords, String open, String close) {
        if (text == null || text.isEmpty() || keywords == null || keywords.isEmpty() || open == null || open.isEmpty()) {
            return text == null ? "" : text;
        }
        String folded = text.toLowerCase(Locale.ROOT);
        if (folded.length() != text.length()) {
            return text;
        }
        boolean[] marks = new boolean[text.length()];
        for (String keyword : keywords) {
            if (keyword == null) {
                continue;
            }
            String needle = keyword.trim().toLowerCase(Locale.ROOT);
            if (needle.isEmpty()) {
                continue;
            }
            int from = 0;
            while (from < folded.length()) {
                int at = folded.indexOf(needle, from);
                if (at < 0) {
                    break;
                }
                int end = Math.min(folded.length(), at + needle.length());
                for (int index = at; index < end; index++) {
                    marks[index] = true;
                }
                from = Math.max(end, at + 1);
            }
        }
        StringBuilder builder = new StringBuilder();
        boolean active = false;
        for (int index = 0; index < text.length(); ) {
            int codePoint = text.codePointAt(index);
            int count = Character.charCount(codePoint);
            boolean on = false;
            for (int offset = 0; offset < count; offset++) {
                if (marks[index + offset]) {
                    on = true;
                    break;
                }
            }
            if (on && !active) {
                builder.append(open);
                active = true;
            } else if (!on && active) {
                builder.append(close);
                active = false;
            }
            builder.appendCodePoint(codePoint);
            index += count;
        }
        if (active) {
            builder.append(close);
        }
        return builder.toString();
    }
}
