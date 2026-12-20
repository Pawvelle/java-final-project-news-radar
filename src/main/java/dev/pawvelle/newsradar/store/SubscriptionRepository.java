package dev.pawvelle.newsradar.store;

import dev.pawvelle.newsradar.util.Text;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class SubscriptionRepository {
    private final SqliteDatabase database;

    public SubscriptionRepository(SqliteDatabase database) {
        this.database = database;
    }

    public List<String> list() {
        return database.read(() -> {
            try (PreparedStatement statement = database.connection().prepareStatement(
                    "SELECT keyword FROM subscriptions ORDER BY keyword_fold ASC, id ASC")) {
                try (ResultSet rows = statement.executeQuery()) {
                    List<String> keywords = new ArrayList<>();
                    while (rows.next()) {
                        keywords.add(rows.getString(1));
                    }
                    return List.copyOf(keywords);
                }
            }
        });
    }

    public boolean add(String keyword) {
        String cleaned = Text.clean(keyword);
        String folded = Text.fold(keyword);
        if (folded.isEmpty()) {
            return false;
        }
        return database.transaction(() -> {
            try (PreparedStatement statement = database.connection().prepareStatement(
                    "INSERT OR IGNORE INTO subscriptions(keyword, keyword_fold, created_at) VALUES (?, ?, ?)")) {
                statement.setString(1, cleaned);
                statement.setString(2, folded);
                statement.setString(3, Instant.now().toString());
                return statement.executeUpdate() > 0;
            }
        });
    }

    public boolean remove(String keyword) {
        String folded = Text.fold(keyword);
        if (folded.isEmpty()) {
            return false;
        }
        return database.transaction(() -> {
            try (PreparedStatement statement = database.connection().prepareStatement(
                    "DELETE FROM subscriptions WHERE keyword_fold = ?")) {
                statement.setString(1, folded);
                return statement.executeUpdate() > 0;
            }
        });
    }
}
