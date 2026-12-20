package dev.pawvelle.newsradar.fetch;

import org.jsoup.Connection;
import org.jsoup.Jsoup;

import java.io.IOException;
import java.net.URI;

public final class JsoupPageFetcher implements PageFetcher {
    private final int timeoutMillis;
    private final int retries;
    private final String userAgent;

    public JsoupPageFetcher(int timeoutMillis, int retries, String userAgent) {
        this.timeoutMillis = timeoutMillis;
        this.retries = Math.max(0, retries);
        this.userAgent = userAgent == null || userAgent.isBlank() ? "NewsRadar/1.0" : userAgent;
    }

    @Override
    public String fetch(String url) {
        validate(url);
        FetchException last = null;
        int attempts = retries + 1;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return request(url);
            } catch (FetchException ex) {
                last = ex;
                if (!ex.retryable() || attempt == attempts) {
                    throw ex;
                }
                sleep(attempt);
            }
        }
        throw last == null ? new FetchException("网络请求失败", false) : last;
    }

    private String request(String url) {
        try {
            Connection.Response response = Jsoup.connect(url)
                    .userAgent(userAgent)
                    .timeout(timeoutMillis)
                    .followRedirects(true)
                    .ignoreHttpErrors(true)
                    .ignoreContentType(true)
                    .maxBodySize(2_000_000)
                    .method(Connection.Method.GET)
                    .execute();
            int status = response.statusCode();
            if (status == 408 || status == 429 || status >= 500) {
                throw new FetchException("HTTP " + status, true);
            }
            if (status >= 400) {
                throw new FetchException("HTTP " + status, false);
            }
            return response.body();
        } catch (FetchException ex) {
            throw ex;
        } catch (IOException ex) {
            String detail = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            throw new FetchException("网络请求失败：" + detail, ex, true);
        }
    }

    private static void validate(String url) {
        if (url == null || url.isBlank()) {
            throw new FetchException("链接为空", false);
        }
        URI uri;
        try {
            uri = URI.create(url.trim());
        } catch (IllegalArgumentException ex) {
            throw new FetchException("链接无效", false);
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw new FetchException("仅支持 http 或 https 链接", false);
        }
    }

    private static void sleep(int attempt) {
        try {
            Thread.sleep(150L * attempt);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new FetchException("请求被中断", false);
        }
    }
}
