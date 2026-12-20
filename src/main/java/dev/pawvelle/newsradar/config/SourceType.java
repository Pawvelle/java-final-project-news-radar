package dev.pawvelle.newsradar.config;

import java.util.Locale;

public enum SourceType {
    FEED,
    HTML;

    public static SourceType parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ConfigException("资讯源类型不能为空");
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "rss", "atom", "feed" -> FEED;
            case "html" -> HTML;
            default -> throw new ConfigException("未知资讯源类型：" + raw.trim());
        };
    }

    public String configValue() {
        return this == HTML ? "html" : "rss";
    }
}
