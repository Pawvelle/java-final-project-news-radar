package dev.pawvelle.newsradar.config;

import java.util.List;

public record AppConfig(
        String database,
        int concurrency,
        int timeoutMillis,
        int retries,
        int politenessDelayMillis,
        String userAgent,
        List<SourceDefinition> sources
) {
    public AppConfig {
        database = database == null || database.isBlank() ? "data/news-radar.db" : database.trim();
        userAgent = userAgent == null || userAgent.isBlank() ? "NewsRadar/1.0" : userAgent.trim();
        sources = sources == null ? List.of() : List.copyOf(sources);
        if (concurrency < 1) {
            throw new ConfigException("concurrency 必须大于 0");
        }
        if (timeoutMillis < 1) {
            throw new ConfigException("timeoutMillis 必须大于 0");
        }
        if (retries < 0) {
            throw new ConfigException("retries 不能为负数");
        }
        if (politenessDelayMillis < 0) {
            throw new ConfigException("politenessDelayMillis 不能为负数");
        }
    }

    public AppConfig withSources(List<SourceDefinition> updated) {
        return new AppConfig(database, concurrency, timeoutMillis, retries, politenessDelayMillis, userAgent, updated);
    }

    public SourceDefinition require(String id) {
        return sources.stream()
                .filter(source -> source.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new ConfigException("找不到资讯源：" + id));
    }
}
