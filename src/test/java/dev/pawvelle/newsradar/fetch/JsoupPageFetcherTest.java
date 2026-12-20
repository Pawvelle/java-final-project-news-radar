package dev.pawvelle.newsradar.fetch;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsoupPageFetcherTest {
    @Test
    void retriesRetryableStatusThenSucceeds() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/item", exchange -> {
            int attempt = calls.incrementAndGet();
            byte[] body = "正文".getBytes(StandardCharsets.UTF_8);
            int status = attempt < 3 ? 503 : 200;
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
            exchange.sendResponseHeaders(status, body.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/item";
            String body = new JsoupPageFetcher(2000, 2, "NewsRadarTest/1.0").fetch(url);
            assertEquals("正文", body);
            assertEquals(3, calls.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void doesNotRetryNotFound() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            byte[] body = "missing".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(404, body.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
            FetchException error = assertThrows(FetchException.class,
                    () -> new JsoupPageFetcher(2000, 3, "NewsRadarTest/1.0").fetch(url));
            assertEquals("HTTP 404", error.getMessage());
            assertTrue(!error.retryable());
            assertEquals(1, calls.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void rejectsNonHttpUrls() {
        FetchException error = assertThrows(FetchException.class,
                () -> new JsoupPageFetcher(1000, 0, "NewsRadarTest/1.0").fetch("file:///tmp/a"));
        assertTrue(error.getMessage().contains("http"));
    }
}
