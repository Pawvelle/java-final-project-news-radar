package dev.pawvelle.newsradar;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectRulesTest {
    private static final List<String> FORBIDDEN = List.of(
            "期末" + "作业",
            "课程" + "设计",
            "期末" + "项目",
            "Pixel" + " Radar",
            "命中" + "率"
    );

    private static final String ASCII_CAT = "/" + "\\" + "_" + "/" + "\\";

    @Test
    void removesCourseworkBranding() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("."))) {
            files.filter(Files::isRegularFile)
                    .filter(path -> !path.toString().contains("/target/"))
                    .filter(path -> !path.toString().contains("/.git/"))
                    .filter(path -> {
                        String name = path.toString();
                        return name.endsWith(".java") || name.endsWith(".md") || name.endsWith(".json");
                    })
                    .forEach(path -> {
                        String text;
                        try {
                            text = Files.readString(path, StandardCharsets.UTF_8);
                        } catch (IOException ex) {
                            throw new IllegalStateException(ex);
                        }
                        for (String phrase : FORBIDDEN) {
                            assertTrue(!text.contains(phrase), path + " 仍包含 " + phrase);
                        }
                        assertTrue(!text.contains(ASCII_CAT), path + " 仍包含旧的字符猫");
                    });
        }
    }

    @Test
    void keepsConsolePrintingInTheCli() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src", "main", "java"))) {
            files.filter(path -> path.toString().endsWith(".java")).forEach(path -> {
                String text;
                try {
                    text = Files.readString(path, StandardCharsets.UTF_8);
                } catch (IOException ex) {
                    throw new IllegalStateException(path.toString(), ex);
                }
                boolean cli = path.toString().contains("/cli/");
                if (!cli) {
                    assertTrue(!text.contains("System.out.print"), path.toString());
                    assertTrue(!text.contains("System.err.print"), path.toString());
                    assertTrue(!text.contains("printStackTrace"), path.toString());
                }
            });
        }
    }
}
