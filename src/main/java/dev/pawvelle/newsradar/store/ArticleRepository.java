package dev.pawvelle.newsradar.store;

import dev.pawvelle.newsradar.domain.Article;
import dev.pawvelle.newsradar.domain.SearchHit;
import dev.pawvelle.newsradar.domain.SortKey;
import dev.pawvelle.newsradar.domain.StatsReport;
import dev.pawvelle.newsradar.util.ArticleMatch;
import dev.pawvelle.newsradar.util.Text;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class ArticleRepository {
    private static final String COLUMNS = """
            id, canonical_url, title, source_id, source_name, publish_date, crawled_at, summary, body
            """;
    private static final String ALIASED = """
            a.id, a.canonical_url, a.title, a.source_id, a.source_name, a.publish_date, a.crawled_at, a.summary, a.body
            """;

    private final SqliteDatabase database;

    public ArticleRepository(SqliteDatabase database) {
        this.database = database;
    }

    public Optional<Article> insertIfAbsent(Article article) {
        return database.transaction(() -> {
            try (PreparedStatement statement = database.connection().prepareStatement("""
                    INSERT OR IGNORE INTO articles(
                        canonical_url, title, source_id, source_name, publish_date, crawled_at, summary, body
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, article.canonicalUrl());
                statement.setString(2, article.title());
                statement.setString(3, article.sourceId());
                statement.setString(4, article.sourceName());
                if (article.publishDate() == null) {
                    statement.setNull(5, Types.VARCHAR);
                } else {
                    statement.setString(5, article.publishDate().toString());
                }
                statement.setString(6, article.crawledAt().toString());
                statement.setString(7, article.summary());
                statement.setString(8, article.body());
                if (statement.executeUpdate() == 0) {
                    return Optional.empty();
                }
                long id;
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (keys.next()) {
                        id = keys.getLong(1);
                    } else {
                        id = idOf(article.canonicalUrl());
                    }
                }
                return Optional.of(article.withId(id));
            }
        });
    }

    public boolean exists(String canonicalUrl) {
        return database.read(() -> {
            try (PreparedStatement statement = database.connection().prepareStatement(
                    "SELECT 1 FROM articles WHERE canonical_url = ? LIMIT 1")) {
                statement.setString(1, canonicalUrl);
                try (ResultSet rows = statement.executeQuery()) {
                    return rows.next();
                }
            }
        });
    }

    public Optional<Article> find(long id) {
        return database.read(() -> {
            try (PreparedStatement statement = database.connection().prepareStatement(
                    "SELECT " + COLUMNS + " FROM articles WHERE id = ?")) {
                statement.setLong(1, id);
                try (ResultSet rows = statement.executeQuery()) {
                    if (!rows.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(map(rows));
                }
            }
        });
    }

    public int count(String sourceId) {
        return database.read(() -> {
            String sql = sourceId == null
                    ? "SELECT COUNT(*) FROM articles"
                    : "SELECT COUNT(*) FROM articles WHERE source_id = ?";
            try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
                if (sourceId != null) {
                    statement.setString(1, sourceId);
                }
                try (ResultSet rows = statement.executeQuery()) {
                    return rows.next() ? rows.getInt(1) : 0;
                }
            }
        });
    }

    public List<Article> page(String sourceId, int limit, int offset) {
        return database.read(() -> {
            String sql = "SELECT " + COLUMNS + " FROM articles"
                    + (sourceId == null ? "" : " WHERE source_id = ?")
                    + " ORDER BY publish_date IS NULL, publish_date DESC, id DESC LIMIT ? OFFSET ?";
            try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
                int index = 1;
                if (sourceId != null) {
                    statement.setString(index++, sourceId);
                }
                statement.setInt(index++, limit);
                statement.setInt(index, offset);
                try (ResultSet rows = statement.executeQuery()) {
                    return readArticles(rows);
                }
            }
        });
    }

    public List<Article> listAll() {
        return database.read(() -> {
            try (PreparedStatement statement = database.connection().prepareStatement(
                    "SELECT " + COLUMNS + " FROM articles ORDER BY publish_date IS NULL, publish_date DESC, id DESC")) {
                try (ResultSet rows = statement.executeQuery()) {
                    return readArticles(rows);
                }
            }
        });
    }

    public long countContaining(String keyword) {
        String folded = Text.fold(keyword);
        if (folded.isEmpty()) {
            return 0;
        }
        return database.read(() -> {
            try (PreparedStatement statement = database.connection().prepareStatement("""
                    SELECT COUNT(*) FROM articles
                    WHERE instr(lower(title), ?) > 0
                       OR instr(lower(summary), ?) > 0
                       OR instr(lower(body), ?) > 0
                       OR instr(lower(source_name), ?) > 0
                    """)) {
                for (int index = 1; index <= 4; index++) {
                    statement.setString(index, folded);
                }
                try (ResultSet rows = statement.executeQuery()) {
                    return rows.next() ? rows.getLong(1) : 0;
                }
            }
        });
    }

    public Map<String, StatsReport.SourceCount> countBySource() {
        return database.read(() -> {
            try (PreparedStatement statement = database.connection().prepareStatement("""
                    SELECT source_id, source_name, COUNT(*) AS total
                    FROM articles
                    GROUP BY source_id, source_name
                    ORDER BY total DESC, source_name ASC
                    """)) {
                try (ResultSet rows = statement.executeQuery()) {
                    Map<String, StatsReport.SourceCount> counts = new LinkedHashMap<>();
                    while (rows.next()) {
                        StatsReport.SourceCount count = new StatsReport.SourceCount(
                                rows.getString("source_id"),
                                rows.getString("source_name"),
                                rows.getLong("total")
                        );
                        counts.put(count.sourceId(), count);
                    }
                    return counts;
                }
            }
        });
    }

    public List<SearchHit> search(List<String> keywords, SortKey sort, int limit) {
        List<String> usable = new ArrayList<>();
        if (keywords != null) {
            for (String keyword : keywords) {
                if (!Text.fold(keyword).isEmpty()) {
                    usable.add(keyword.trim());
                }
            }
        }
        if (usable.isEmpty()) {
            return List.of();
        }
        int bounded = Math.min(200, Math.max(1, limit));
        SortKey order = sort == null ? SortKey.RELEVANCE : sort;
        if (database.fts() && usable.stream().allMatch(keyword -> keyword.codePointCount(0, keyword.length()) >= 3)) {
            try {
                return searchFts(usable, order, bounded);
            } catch (StorageException ex) {
                if (!ftsQueryError(ex)) {
                    throw ex;
                }
            }
        }
        return searchScan(usable, order, bounded);
    }

    private List<SearchHit> searchFts(List<String> keywords, SortKey sort, int limit) {
        ScoreSql score = score(keywords);
        String sql = "SELECT " + ALIASED + ", " + score.expression() + " AS score"
                + " FROM articles a JOIN articles_fts ON articles_fts.rowid = a.id"
                + " WHERE articles_fts MATCH ?"
                + " ORDER BY " + orderBy(sort)
                + " LIMIT ?";
        List<Object> parameters = new ArrayList<>(score.parameters());
        parameters.add(ftsQuery(keywords));
        parameters.add(limit);
        return queryHits(sql, parameters, keywords);
    }

    private List<SearchHit> searchScan(List<String> keywords, SortKey sort, int limit) {
        ScoreSql score = score(keywords);
        StringBuilder where = new StringBuilder();
        List<String> whereParameters = new ArrayList<>();
        for (int index = 0; index < keywords.size(); index++) {
            if (index > 0) {
                where.append(" AND ");
            }
            where.append("""
                    (instr(lower(a.title), ?) > 0
                      OR instr(lower(a.summary), ?) > 0
                      OR instr(lower(a.body), ?) > 0
                      OR instr(lower(a.source_name), ?) > 0)
                    """);
            String folded = Text.fold(keywords.get(index));
            whereParameters.add(folded);
            whereParameters.add(folded);
            whereParameters.add(folded);
            whereParameters.add(folded);
        }
        String sql = "SELECT " + ALIASED + ", " + score.expression() + " AS score"
                + " FROM articles a WHERE " + where
                + " ORDER BY " + orderBy(sort)
                + " LIMIT ?";
        List<Object> parameters = new ArrayList<>(score.parameters());
        parameters.addAll(whereParameters);
        parameters.add(limit);
        return queryHits(sql, parameters, keywords);
    }

    private List<SearchHit> queryHits(String sql, List<Object> parameters, List<String> keywords) {
        return database.read(() -> {
            try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
                bind(statement, parameters);
                try (ResultSet rows = statement.executeQuery()) {
                    List<SearchHit> hits = new ArrayList<>();
                    while (rows.next()) {
                        Article article = map(rows);
                        hits.add(new SearchHit(article, rows.getInt("score"), ArticleMatch.matched(article, keywords)));
                    }
                    return List.copyOf(hits);
                }
            }
        });
    }

    private long idOf(String canonicalUrl) throws Exception {
        try (PreparedStatement statement = database.connection().prepareStatement(
                "SELECT id FROM articles WHERE canonical_url = ?")) {
            statement.setString(1, canonicalUrl);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new StorageException("写入文章后未能读回编号");
                }
                return rows.getLong(1);
            }
        }
    }

    private static void bind(PreparedStatement statement, List<Object> parameters) throws Exception {
        for (int index = 0; index < parameters.size(); index++) {
            Object parameter = parameters.get(index);
            if (parameter instanceof Integer number) {
                statement.setInt(index + 1, number);
            } else {
                statement.setString(index + 1, String.valueOf(parameter));
            }
        }
    }

    private static List<Article> readArticles(ResultSet rows) throws Exception {
        List<Article> articles = new ArrayList<>();
        while (rows.next()) {
            articles.add(map(rows));
        }
        return List.copyOf(articles);
    }

    private static Article map(ResultSet rows) throws Exception {
        String publishDate = rows.getString("publish_date");
        return new Article(
                rows.getLong("id"),
                rows.getString("canonical_url"),
                rows.getString("title"),
                rows.getString("source_id"),
                rows.getString("source_name"),
                publishDate == null || publishDate.isBlank() ? null : LocalDate.parse(publishDate),
                Instant.parse(rows.getString("crawled_at")),
                rows.getString("summary"),
                rows.getString("body")
        );
    }

    private static ScoreSql score(List<String> keywords) {
        StringBuilder expression = new StringBuilder();
        List<String> parameters = new ArrayList<>();
        for (int index = 0; index < keywords.size(); index++) {
            if (index > 0) {
                expression.append(" + ");
            }
            expression.append("(CASE WHEN instr(lower(a.title), ?) > 0 THEN 8 ELSE 0 END")
                    .append(" + CASE WHEN instr(lower(a.summary), ?) > 0 THEN 5 ELSE 0 END")
                    .append(" + CASE WHEN instr(lower(a.body), ?) > 0 THEN 2 ELSE 0 END")
                    .append(" + CASE WHEN instr(lower(a.source_name), ?) > 0 THEN 3 ELSE 0 END)");
            String folded = Text.fold(keywords.get(index));
            parameters.add(folded);
            parameters.add(folded);
            parameters.add(folded);
            parameters.add(folded);
        }
        return new ScoreSql(expression.toString(), parameters);
    }

    private static String orderBy(SortKey sort) {
        if (sort == SortKey.DATE) {
            return "a.publish_date IS NULL, a.publish_date DESC, a.id DESC";
        }
        return "score DESC, a.publish_date IS NULL, a.publish_date DESC, a.id DESC";
    }

    private static String ftsQuery(List<String> keywords) {
        StringBuilder builder = new StringBuilder();
        for (String keyword : keywords) {
            if (!builder.isEmpty()) {
                builder.append(" AND ");
            }
            builder.append('"').append(keyword.replace("\"", "\"\"")).append('"');
        }
        return builder.toString();
    }

    private static boolean ftsQueryError(StorageException exception) {
        String message = ((exception.getMessage() == null ? "" : exception.getMessage()) + " "
                + (exception.getCause() == null || exception.getCause().getMessage() == null
                ? "" : exception.getCause().getMessage())).toLowerCase(Locale.ROOT);
        return message.contains("fts") || message.contains("trigram");
    }

    private record ScoreSql(String expression, List<String> parameters) {
    }
}
