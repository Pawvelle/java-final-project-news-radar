package dev.pawvelle.newsradar.cli;

import dev.pawvelle.newsradar.config.SourceDefinition;
import dev.pawvelle.newsradar.config.SourceType;

import java.util.Map;

final class SourceSpecs {
    private SourceSpecs() {
    }

    static SourceDefinition fromFlags(Map<String, String> flags) {
        SourceType type = SourceType.parse(required(flags, "type"));
        String item = flags.getOrDefault("item", "");
        if (type == SourceType.HTML && item.isBlank()) {
            throw new UsageException("HTML 资讯源需要 --item。");
        }
        String title = flags.getOrDefault("title", "a");
        String link = flags.getOrDefault("link", title);
        boolean fetchDetail = flags.containsKey("fetch-detail")
                ? Boolean.parseBoolean(flags.get("fetch-detail"))
                : type == SourceType.HTML;
        boolean enabled = !flags.containsKey("enabled") || Boolean.parseBoolean(flags.get("enabled"));
        int maxPages = flags.containsKey("max-pages") ? positive(flags.get("max-pages")) : 1;
        return new SourceDefinition(
                required(flags, "id"),
                required(flags, "name"),
                type,
                enabled,
                required(flags, "url"),
                flags.getOrDefault("pagination", ""),
                maxPages,
                item,
                title,
                link,
                flags.getOrDefault("date", ""),
                flags.getOrDefault("content", ""),
                flags.getOrDefault("detail", ""),
                fetchDetail
        );
    }

    private static String required(Map<String, String> flags, String name) {
        String value = flags.get(name);
        if (value == null || value.isBlank()) {
            throw new UsageException("缺少 --" + name);
        }
        return value;
    }

    private static int positive(String raw) {
        try {
            int value = Integer.parseInt(raw);
            if (value < 1) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException ex) {
            throw new UsageException("max-pages 需要正整数。");
        }
    }
}
