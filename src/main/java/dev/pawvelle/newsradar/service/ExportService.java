package dev.pawvelle.newsradar.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import dev.pawvelle.newsradar.config.ConfigException;
import dev.pawvelle.newsradar.domain.Article;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ExportService {
    private static final ObjectMapper MAPPER = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    public Path markdown(List<Article> articles, Path path) {
        StringBuilder builder = new StringBuilder();
        builder.append("# 资讯导出\n\n");
        for (Article article : articles) {
            builder.append("## ").append(article.title()).append("\n\n");
            builder.append("- 编号：").append(article.id()).append('\n');
            builder.append("- 来源：").append(article.sourceName()).append('\n');
            builder.append("- 日期：").append(article.publishDate() == null ? "" : article.publishDate()).append('\n');
            builder.append("- 链接：").append(article.canonicalUrl()).append("\n\n");
            if (!article.summary().isBlank()) {
                builder.append(article.summary()).append("\n\n");
            }
            if (!article.body().isBlank()) {
                builder.append(article.body()).append("\n\n");
            }
        }
        return write(path, builder.toString());
    }

    public Path json(List<Article> articles, Path path) {
        List<ArticleExport> views = new ArrayList<>();
        for (Article article : articles) {
            views.add(new ArticleExport(
                    article.id(),
                    article.title(),
                    article.canonicalUrl(),
                    article.sourceId(),
                    article.sourceName(),
                    article.publishDate() == null ? "" : article.publishDate().toString(),
                    article.crawledAt().toString(),
                    article.summary(),
                    article.body()
            ));
        }
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            MAPPER.writeValue(path.toFile(), views);
            return path;
        } catch (IOException ex) {
            throw new ConfigException("导出失败：" + ex.getMessage(), ex);
        }
    }

    private static Path write(Path path, String content) {
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(path, content, StandardCharsets.UTF_8);
            return path;
        } catch (IOException ex) {
            throw new ConfigException("导出失败：" + ex.getMessage(), ex);
        }
    }

    public record ArticleExport(
            long id,
            String title,
            String url,
            String sourceId,
            String source,
            String publishDate,
            String crawledAt,
            String summary,
            String body
    ) {
    }
}
