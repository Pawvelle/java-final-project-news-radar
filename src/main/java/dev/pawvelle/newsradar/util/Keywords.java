package dev.pawvelle.newsradar.util;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Keywords {
    private Keywords() {
    }

    public static List<String> split(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        Map<String, String> unique = new LinkedHashMap<>();
        for (String part : query.trim().split("\\s+")) {
            if (part.isBlank()) {
                continue;
            }
            unique.putIfAbsent(part.toLowerCase(Locale.ROOT), part);
        }
        return List.copyOf(unique.values());
    }
}
