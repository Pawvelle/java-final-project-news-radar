package dev.pawvelle.newsradar.config;

import java.util.ArrayList;
import java.util.List;

final class ConfigFile {
    private String database;
    private Integer concurrency;
    private Integer timeoutMillis;
    private Integer retries;
    private Integer politenessDelayMillis;
    private String userAgent;
    private List<SourceFile> sources = new ArrayList<>();

    static ConfigFile from(AppConfig config) {
        ConfigFile file = new ConfigFile();
        file.database = config.database();
        file.concurrency = config.concurrency();
        file.timeoutMillis = config.timeoutMillis();
        file.retries = config.retries();
        file.politenessDelayMillis = config.politenessDelayMillis();
        file.userAgent = config.userAgent();
        file.sources = new ArrayList<>();
        for (SourceDefinition source : config.sources()) {
            file.sources.add(SourceFile.from(source));
        }
        return file;
    }

    AppConfig toConfig() {
        List<SourceDefinition> definitions = new ArrayList<>();
        if (sources != null) {
            for (SourceFile source : sources) {
                definitions.add(source.toDefinition());
            }
        }
        return new AppConfig(
                database,
                value(concurrency, 4),
                value(timeoutMillis, 15_000),
                value(retries, 2),
                value(politenessDelayMillis, 400),
                userAgent,
                definitions
        );
    }

    private static int value(Integer number, int fallback) {
        return number == null ? fallback : number;
    }

    public String getDatabase() {
        return database;
    }

    public void setDatabase(String database) {
        this.database = database;
    }

    public Integer getConcurrency() {
        return concurrency;
    }

    public void setConcurrency(Integer concurrency) {
        this.concurrency = concurrency;
    }

    public Integer getTimeoutMillis() {
        return timeoutMillis;
    }

    public void setTimeoutMillis(Integer timeoutMillis) {
        this.timeoutMillis = timeoutMillis;
    }

    public Integer getRetries() {
        return retries;
    }

    public void setRetries(Integer retries) {
        this.retries = retries;
    }

    public Integer getPolitenessDelayMillis() {
        return politenessDelayMillis;
    }

    public void setPolitenessDelayMillis(Integer politenessDelayMillis) {
        this.politenessDelayMillis = politenessDelayMillis;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }

    public List<SourceFile> getSources() {
        return sources;
    }

    public void setSources(List<SourceFile> sources) {
        this.sources = sources;
    }
}
