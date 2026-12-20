package dev.pawvelle.newsradar.store;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.locks.ReentrantLock;

public final class SqliteDatabase implements AutoCloseable {
    private final Connection connection;
    private final ReentrantLock lock = new ReentrantLock();
    private final boolean fts;

    public SqliteDatabase(Path path) {
        try {
            Path absolute = path.toAbsolutePath();
            Path parent = absolute.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            connection = DriverManager.getConnection("jdbc:sqlite:" + absolute);
            connection.setAutoCommit(true);
            fts = initialize();
        } catch (SQLException | IOException ex) {
            throw new StorageException("无法打开数据库：" + path, ex);
        }
    }

    public boolean fts() {
        return fts;
    }

    public Connection connection() {
        if (!lock.isHeldByCurrentThread()) {
            throw new IllegalStateException("必须在存储锁内访问连接");
        }
        return connection;
    }

    public <T> T transaction(SqlCall<T> work) {
        lock.lock();
        try {
            boolean outer = lock.getHoldCount() == 1;
            try {
                if (outer) {
                    connection.setAutoCommit(false);
                }
                T value = work.run();
                if (outer) {
                    connection.commit();
                }
                return value;
            } catch (Exception ex) {
                if (outer) {
                    rollbackQuietly();
                }
                throw wrap(ex);
            } finally {
                if (outer) {
                    enableAutoCommit();
                }
            }
        } finally {
            lock.unlock();
        }
    }

    public <T> T read(SqlCall<T> work) {
        lock.lock();
        try {
            return work.run();
        } catch (Exception ex) {
            throw wrap(ex);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void close() {
        lock.lock();
        try {
            connection.close();
        } catch (SQLException ex) {
            throw new StorageException("关闭数据库失败", ex);
        } finally {
            lock.unlock();
        }
    }

    private boolean initialize() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.execute("PRAGMA encoding = \"UTF-8\"");
            statement.execute("PRAGMA journal_mode = WAL");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS articles (
                        id INTEGER PRIMARY KEY,
                        canonical_url TEXT NOT NULL UNIQUE,
                        title TEXT NOT NULL,
                        source_id TEXT NOT NULL,
                        source_name TEXT NOT NULL,
                        publish_date TEXT,
                        crawled_at TEXT NOT NULL,
                        summary TEXT NOT NULL DEFAULT '',
                        body TEXT NOT NULL DEFAULT ''
                    )
                    """);
            statement.execute("CREATE INDEX IF NOT EXISTS idx_articles_source ON articles(source_id)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_articles_date ON articles(publish_date)");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS subscriptions (
                        id INTEGER PRIMARY KEY,
                        keyword TEXT NOT NULL,
                        keyword_fold TEXT NOT NULL UNIQUE,
                        created_at TEXT NOT NULL
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS crawl_log (
                        id INTEGER PRIMARY KEY,
                        run_id TEXT NOT NULL,
                        source_id TEXT NOT NULL,
                        source_name TEXT NOT NULL,
                        run_started_at TEXT NOT NULL,
                        finished_at TEXT NOT NULL,
                        success INTEGER NOT NULL,
                        fetched_count INTEGER NOT NULL,
                        new_count INTEGER NOT NULL,
                        duration_millis INTEGER NOT NULL,
                        error TEXT
                    )
                    """);
            statement.execute("CREATE INDEX IF NOT EXISTS idx_crawl_log_started ON crawl_log(run_started_at)");
            if (!createFts(statement)) {
                return false;
            }
            statement.execute("""
                    CREATE TRIGGER IF NOT EXISTS articles_ai AFTER INSERT ON articles BEGIN
                        INSERT INTO articles_fts(rowid, title, summary, body, source_name)
                        VALUES (new.id, new.title, new.summary, new.body, new.source_name);
                    END
                    """);
            statement.execute("""
                    CREATE TRIGGER IF NOT EXISTS articles_ad AFTER DELETE ON articles BEGIN
                        INSERT INTO articles_fts(articles_fts, rowid, title, summary, body, source_name)
                        VALUES ('delete', old.id, old.title, old.summary, old.body, old.source_name);
                    END
                    """);
            statement.execute("""
                    CREATE TRIGGER IF NOT EXISTS articles_au AFTER UPDATE ON articles BEGIN
                        INSERT INTO articles_fts(articles_fts, rowid, title, summary, body, source_name)
                        VALUES ('delete', old.id, old.title, old.summary, old.body, old.source_name);
                        INSERT INTO articles_fts(rowid, title, summary, body, source_name)
                        VALUES (new.id, new.title, new.summary, new.body, new.source_name);
                    END
                    """);
            return true;
        }
    }

    private static boolean createFts(Statement statement) throws SQLException {
        try {
            statement.execute("""
                    CREATE VIRTUAL TABLE IF NOT EXISTS articles_fts USING fts5(
                        title, summary, body, source_name,
                        content='articles', content_rowid='id',
                        tokenize='trigram case_sensitive 0'
                    )
                    """);
            return true;
        } catch (SQLException ex) {
            statement.execute("DROP TABLE IF EXISTS articles_fts");
            return false;
        }
    }

    private void rollbackQuietly() {
        try {
            connection.rollback();
        } catch (SQLException ex) {
            // 回滚失败时仍把原始错误抛出去。
        }
    }

    private void enableAutoCommit() {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException ex) {
            throw new StorageException("恢复数据库提交模式失败", ex);
        }
    }

    private static RuntimeException wrap(Exception ex) {
        if (ex instanceof RuntimeException runtime) {
            return runtime;
        }
        return new StorageException("存储失败：" + ex.getMessage(), ex);
    }
}
