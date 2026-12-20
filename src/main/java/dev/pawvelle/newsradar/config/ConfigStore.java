package dev.pawvelle.newsradar.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ConfigStore {
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .enable(SerializationFeature.INDENT_OUTPUT);

    private Path path;
    private AppConfig config;

    private ConfigStore(Path path, AppConfig config) {
        this.path = path;
        this.config = validate(config);
    }

    public static ConfigStore open(Path explicit) {
        try {
            if (explicit != null) {
                if (!Files.isRegularFile(explicit)) {
                    throw new ConfigException("找不到配置文件：" + explicit);
                }
                return new ConfigStore(explicit, read(explicit));
            }
            Path standard = Path.of("config", "sources.json");
            if (Files.isRegularFile(standard)) {
                return new ConfigStore(standard, read(standard));
            }
            try (InputStream input = ConfigStore.class.getResourceAsStream("/config/sources.json")) {
                if (input == null) {
                    throw new ConfigException("未找到资讯源配置。");
                }
                return new ConfigStore(null, MAPPER.readValue(input, ConfigFile.class).toConfig());
            }
        } catch (IOException ex) {
            throw new ConfigException("读取配置失败：" + ex.getMessage(), ex);
        }
    }

    public AppConfig config() {
        return config;
    }

    public Path path() {
        return path;
    }

    public void setEnabled(String id, boolean enabled) {
        List<SourceDefinition> updated = new ArrayList<>();
        boolean found = false;
        for (SourceDefinition source : config.sources()) {
            if (source.id().equals(id)) {
                updated.add(source.withEnabled(enabled));
                found = true;
            } else {
                updated.add(source);
            }
        }
        if (!found) {
            throw new ConfigException("找不到资讯源：" + id);
        }
        replace(updated);
    }

    public SourceDefinition add(SourceDefinition source) {
        source.validate();
        if (config.sources().stream().anyMatch(existing -> existing.id().equals(source.id()))) {
            throw new ConfigException("资讯源已存在：" + source.id());
        }
        List<SourceDefinition> updated = new ArrayList<>(config.sources());
        updated.add(source);
        replace(updated);
        return source;
    }

    private void replace(List<SourceDefinition> sources) {
        config = config.withSources(sources);
        save();
    }

    private void save() {
        try {
            if (path == null) {
                path = Path.of("config", "sources.json");
            }
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            MAPPER.writeValue(path.toFile(), ConfigFile.from(config));
        } catch (IOException ex) {
            throw new ConfigException("保存配置失败：" + ex.getMessage(), ex);
        }
    }

    private static AppConfig read(Path file) throws IOException {
        return MAPPER.readValue(file.toFile(), ConfigFile.class).toConfig();
    }

    private static AppConfig validate(AppConfig loaded) {
        Set<String> seen = new HashSet<>();
        for (SourceDefinition source : loaded.sources()) {
            source.validate();
            if (!seen.add(source.id())) {
                throw new ConfigException("资讯源标识重复：" + source.id());
            }
        }
        return loaded;
    }
}
