package dev.pawvelle.newsradar.store;

import dev.pawvelle.newsradar.domain.CrawlReport;
import dev.pawvelle.newsradar.domain.SourceCrawlResult;
import dev.pawvelle.newsradar.domain.StatsReport;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Types;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public final class CrawlLogRepository {
    private final SqliteDatabase database;

    public CrawlLogRepository(SqliteDatabase database) {
        this.database = database;
    }

    public void save(CrawlReport report) {
        String runId = UUID.randomUUID().toString();
        database.transaction(() -> {
            try (PreparedStatement statement = database.connection().prepareStatement("""
                    INSERT INTO crawl_log(
                        run_id, source_id, source_name, run_started_at, finished_at,
                        success, fetched_count, new_count, duration_millis, error
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                for (SourceCrawlResult result : report.results()) {
                    statement.setString(1, runId);
                    statement.setString(2, result.sourceId());
                    statement.setString(3, result.sourceName());
                    statement.setString(4, report.startedAt().toString());
                    statement.setString(5, report.finishedAt().toString());
                    statement.setInt(6, result.success() ? 1 : 0);
                    statement.setInt(7, result.fetchedCount());
                    statement.setInt(8, result.newCount());
                    statement.setLong(9, result.duration().toMillis());
                    if (result.error().isBlank()) {
                        statement.setNull(10, Types.VARCHAR);
                    } else {
                        statement.setString(10, result.error());
                    }
                    statement.addBatch();
                }
                statement.executeBatch();
            }
            return null;
        });
    }

    public Optional<StatsReport.LastCrawl> latest() {
        return database.read(() -> {
            String runId;
            try (PreparedStatement statement = database.connection().prepareStatement(
                    "SELECT run_id FROM crawl_log ORDER BY run_started_at DESC, id DESC LIMIT 1")) {
                try (ResultSet rows = statement.executeQuery()) {
                    if (!rows.next()) {
                        return Optional.empty();
                    }
                    runId = rows.getString(1);
                }
            }
            try (PreparedStatement statement = database.connection().prepareStatement("""
                    SELECT SUM(CASE WHEN success = 1 THEN 0 ELSE 1 END),
                           SUM(new_count),
                           MAX(finished_at)
                    FROM crawl_log
                    WHERE run_id = ?
                    """)) {
                statement.setString(1, runId);
                try (ResultSet rows = statement.executeQuery()) {
                    if (!rows.next() || rows.getString(3) == null) {
                        return Optional.empty();
                    }
                    int failed = rows.getInt(1);
                    int added = rows.getInt(2);
                    return Optional.of(new StatsReport.LastCrawl(
                            Instant.parse(rows.getString(3)),
                            failed == 0,
                            added,
                            failed
                    ));
                }
            }
        });
    }
}
