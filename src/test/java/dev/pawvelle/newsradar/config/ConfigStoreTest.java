package dev.pawvelle.newsradar.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigStoreTest {
    @Test
    void loadsPresets() {
        AppConfig config = ConfigStore.open(Path.of("config", "sources.json")).config();

        assertEquals("hue-notice", config.sources().get(0).id());
        assertTrue(config.sources().get(0).enabled());
        assertEquals(SourceType.HTML, config.sources().get(0).type());
        assertTrue(config.sources().get(0).paginationTemplate().contains("{page}"));
        assertEquals("https://www.hue.edu.cn/14852/list.htm", config.require("hue-news").url());
        assertFalse(config.require("bbc-news").enabled());
        assertEquals(SourceType.FEED, config.require("github-blog").type());
        assertEquals("https://github.blog/feed/", config.require("github-blog").url());
    }

    @Test
    void enableAndAddRoundTrip() throws Exception {
        Path file = Files.createTempDirectory("news-radar-config").resolve("sources.json");
        Files.copy(Path.of("config", "sources.json"), file);
        ConfigStore store = ConfigStore.open(file);
        store.setEnabled("bbc-news", true);
        store.add(new SourceDefinition(
                "local-feed",
                "本地示例",
                SourceType.FEED,
                false,
                "https://example.com/feed.xml",
                "",
                1,
                "",
                "",
                "",
                "",
                "",
                "",
                false
        ));

        AppConfig reloaded = ConfigStore.open(file).config();
        assertTrue(reloaded.require("bbc-news").enabled());
        assertFalse(reloaded.require("local-feed").enabled());
        assertEquals(SourceType.FEED, reloaded.require("local-feed").type());
        assertThrows(ConfigException.class, () -> ConfigStore.open(file).setEnabled("missing", false));
    }
}
