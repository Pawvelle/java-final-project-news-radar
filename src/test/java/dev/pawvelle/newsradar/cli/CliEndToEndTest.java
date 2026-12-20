package dev.pawvelle.newsradar.cli;

import com.sun.net.httpserver.HttpServer;
import dev.pawvelle.newsradar.config.ConfigStore;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CliEndToEndTest {
    @Test
    void helpAndEofDoNotCrash() throws Exception {
        Outcome help = run(null, null, "", "--help");
        assertEquals(0, help.code());
        assertTrue(help.stdout().contains("search"));
        assertTrue(help.stdout().contains("subscriptions"));
        assertFalse(help.stdout().contains("\u001B"));

        Path directory = Files.createTempDirectory("news-radar-eof");
        Path config = directory.resolve("sources.json");
        Path database = directory.resolve("radar.db");
        Files.writeString(config, """
                {
                  "database": "%s",
                  "sources": [
                    {"id": "demo", "name": "示例", "type": "rss", "enabled": false, "url": "https://example.com/feed.xml"}
                  ]
                }
                """.formatted(database.toString().replace("\\", "\\\\")), StandardCharsets.UTF_8);
        Outcome eof = run(config, database, "", "");
        assertEquals(0, eof.code());
        assertTrue(eof.stdout().contains("News Radar"));
        assertTrue(eof.stdout().contains("再见。"));
        assertFalse(eof.stdout().contains("\u001B"));
        assertFalse(eof.stderr().contains("Exception"));
    }

    @Test
    void crawlsLocalSiteAndServesTheArchive() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/list.htm", exchange -> respond(exchange, """
                <ul><li class="news"><a href="/post.htm">奖学金评选通知</a><span class="date">2024-12-20</span></li></ul>
                """));
        server.createContext("/post.htm", exchange -> respond(exchange, """
                <div class="content"><p>请于下周提交国家奖学金材料。</p></div>
                """));
        server.start();
        Path directory = Files.createTempDirectory("news-radar-e2e");
        Path database = directory.resolve("radar.db");
        Path config = directory.resolve("sources.json");
        int port = server.getAddress().getPort();
        Files.writeString(config, """
                {
                  "database": "%s",
                  "concurrency": 2,
                  "timeoutMillis": 3000,
                  "retries": 0,
                  "politenessDelayMillis": 0,
                  "userAgent": "NewsRadarTest/1.0",
                  "sources": [{
                    "id": "local",
                    "name": "本地示例",
                    "type": "html",
                    "enabled": true,
                    "url": "http://127.0.0.1:%d/list.htm",
                    "maxPages": 1,
                    "itemSelector": "li.news",
                    "titleSelector": "a",
                    "linkSelector": "a",
                    "dateSelector": ".date",
                    "detailContentSelector": ".content",
                    "fetchDetail": true
                  }]
                }
                """.formatted(database.toString().replace("\\", "\\\\"), port), StandardCharsets.UTF_8);
        try {
            Outcome added = run(config, database, "", "subscriptions", "add", "奖学金");
            assertEquals(0, added.code(), added.stderr());

            Outcome crawled = run(config, database, "", "crawl");
            assertEquals(0, crawled.code(), crawled.stdout() + crawled.stderr());
            assertTrue(crawled.stdout().contains("奖学金评选通知"));
            assertTrue(crawled.stdout().contains("订阅命中"));
            assertFalse(crawled.stdout().contains("Exception"));

            Outcome listed = run(config, database, "", "list");
            assertEquals(0, listed.code(), listed.stderr());
            assertTrue(listed.stdout().contains("编号"));
            assertTrue(listed.stdout().contains("奖学金评选通知"));

            Outcome found = run(config, database, "", "search", "材料");
            assertEquals(0, found.code(), found.stderr());
            assertTrue(found.stdout().contains("奖学金评选通知"));

            Outcome shown = run(config, database, "", "show", "1");
            assertEquals(0, shown.code(), shown.stderr());
            assertTrue(shown.stdout().contains("请于下周提交国家奖学金材料。"));
            assertTrue(shown.stdout().contains("http://127.0.0.1:" + port + "/post.htm"));

            Outcome stats = run(config, database, "", "stats");
            assertEquals(0, stats.code(), stats.stderr());
            assertTrue(stats.stdout().contains("文章总数  1"));
            assertTrue(stats.stdout().contains("启用来源"));

            Path json = directory.resolve("out.json");
            Outcome exported = run(config, database, "", "export", "--format", "json", "--out", json.toString());
            assertEquals(0, exported.code(), exported.stderr());
            assertTrue(Files.readString(json).contains("奖学金评选通知"));

            Outcome again = run(config, database, "", "crawl");
            assertEquals(0, again.code(), again.stdout() + again.stderr());
            assertTrue(again.stdout().contains("新增 0"));

            assertEquals(0, run(config, database, "", "sources", "disable", "local").code());
            assertFalse(ConfigStore.open(config).config().require("local").enabled());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void reportsAFailedSourceWithoutAStackTrace() throws Exception {
        Path directory = Files.createTempDirectory("news-radar-fail");
        Path config = directory.resolve("sources.json");
        Path database = directory.resolve("radar.db");
        Files.writeString(config, """
                {
                  "database": "%s",
                  "timeoutMillis": 500,
                  "retries": 0,
                  "sources": [{
                    "id": "down",
                    "name": "不可达",
                    "type": "rss",
                    "enabled": true,
                    "url": "http://127.0.0.1:9/feed.xml"
                  }]
                }
                """.formatted(database.toString().replace("\\", "\\\\")), StandardCharsets.UTF_8);
        Outcome outcome = run(config, database, "", "crawl");
        assertEquals(1, outcome.code());
        assertTrue(outcome.stdout().contains("✗"));
        assertTrue(outcome.stdout().contains("已入库"));
        assertFalse(outcome.stdout().contains("\u001B"));
        assertFalse(outcome.stdout().contains("Exception in thread"));
        assertFalse(outcome.stderr().contains("Exception in thread"));
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, String html) throws java.io.IOException {
        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(body);
        }
    }

    private static Outcome run(Path config, Path database, String stdin, String... args) {
        List<String> command = new ArrayList<>();
        if (config != null) {
            command.add("--config");
            command.add(config.toString());
        }
        if (database != null) {
            command.add("--db");
            command.add(database.toString());
        }
        if (!(args.length == 1 && args[0].isEmpty())) {
            command.addAll(List.of(args));
        }
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(stdout, true, StandardCharsets.UTF_8);
        PrintStream err = new PrintStream(stderr, true, StandardCharsets.UTF_8);
        int code = new CommandLine().execute(
                command.toArray(String[]::new),
                new ByteArrayInputStream(stdin.getBytes(StandardCharsets.UTF_8)),
                out,
                err
        );
        return new Outcome(code, stdout.toString(StandardCharsets.UTF_8), stderr.toString(StandardCharsets.UTF_8));
    }

    private record Outcome(int code, String stdout, String stderr) {
    }
}
