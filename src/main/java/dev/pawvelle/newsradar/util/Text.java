package dev.pawvelle.newsradar.util;

import java.util.Locale;

public final class Text {
    private Text() {
    }

    public static String clean(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\u00A0', ' ').replaceAll("\\s+", " ").trim();
    }

    public static String fold(String value) {
        return clean(value).toLowerCase(Locale.ROOT);
    }

    public static String body(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String normalized = value.replace("\r\n", "\n").replace('\r', '\n').replace('\u00A0', ' ');
        normalized = normalized.replaceAll("[\\t\\f ]+", " ");
        normalized = normalized.replaceAll(" *\\n *", "\n");
        normalized = normalized.replaceAll("\\n{3,}", "\n\n");
        return normalized.trim();
    }

    public static String excerpt(String value, int maxCodePoints) {
        String cleaned = clean(value);
        if (cleaned.isEmpty() || maxCodePoints <= 0) {
            return "";
        }
        if (cleaned.codePointCount(0, cleaned.length()) <= maxCodePoints) {
            return cleaned;
        }
        int end = cleaned.offsetByCodePoints(0, maxCodePoints);
        return cleaned.substring(0, end).trim() + "…";
    }

    public static String limit(String value, int maxCodePoints) {
        if (value == null || value.isBlank() || maxCodePoints <= 0) {
            return "";
        }
        String trimmed = value.trim();
        if (trimmed.codePointCount(0, trimmed.length()) <= maxCodePoints) {
            return trimmed;
        }
        return trimmed.substring(0, trimmed.offsetByCodePoints(0, maxCodePoints));
    }

    public static boolean containsFolded(String haystack, String keyword) {
        String needle = fold(keyword);
        if (needle.isEmpty()) {
            return false;
        }
        return fold(haystack).contains(needle);
    }
}
