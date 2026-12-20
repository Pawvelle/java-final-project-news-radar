package dev.pawvelle.newsradar.fetch;

import java.net.URI;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * 限制同时发起的请求数，并按主机拉开请求间隔。
 */
public final class PoliteFetcher implements PageFetcher {
    private final PageFetcher delegate;
    private final Semaphore permits;
    private final long delayNanos;
    private final ConcurrentHashMap<String, HostGate> gates = new ConcurrentHashMap<>();

    public PoliteFetcher(PageFetcher delegate, int concurrency, long delayMillis) {
        this.delegate = delegate;
        this.permits = new Semaphore(Math.max(1, concurrency));
        this.delayNanos = Math.max(0, delayMillis) * 1_000_000L;
    }

    @Override
    public String fetch(String url) {
        gates.computeIfAbsent(hostOf(url), key -> new HostGate()).await(delayNanos);
        try {
            permits.acquire();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new FetchException("请求被中断", false);
        }
        try {
            return delegate.fetch(url);
        } finally {
            permits.release();
        }
    }

    private static String hostOf(String url) {
        try {
            String host = URI.create(url).getHost();
            return host == null ? "" : host.toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException | NullPointerException ex) {
            return "";
        }
    }

    private static final class HostGate {
        private long nextAllowed;

        synchronized void await(long delay) {
            long now = System.nanoTime();
            long start = Math.max(now, nextAllowed);
            nextAllowed = start + delay;
            long wait = start - now;
            if (wait <= 0) {
                return;
            }
            try {
                TimeUnit.NANOSECONDS.sleep(wait);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new FetchException("请求被中断", false);
            }
        }
    }
}
