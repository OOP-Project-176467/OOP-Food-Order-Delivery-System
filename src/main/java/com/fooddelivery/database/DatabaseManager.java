package com.fooddelivery.database;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * Manages SQLite JDBC connections, configuration resolution, schema initialization, and transactions.
 */
public class DatabaseManager implements AutoCloseable {
    public static final String DEFAULT_DB_URL = "jdbc:sqlite:data/fooddelivery.db";
    public static final String DB_URL_PROPERTY = "fooddelivery.db.url";
    public static final String CONFIG_FILE_NAME = "database.properties";
    private static final String SQLITE_PREFIX = "jdbc:sqlite:";
    private static final String IN_MEMORY_URL = "jdbc:sqlite::memory:";
    private static final String SCHEMA_RESOURCE = "/db/schema.sql";

    private final String jdbcUrl;
    private final boolean inMemory;
    private Connection sharedMemoryConnection;

    @FunctionalInterface
    public interface SqlConsumer<T> {
        void accept(T value) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlFunction<T, R> {
        R apply(T value) throws SQLException;
    }

    public DatabaseManager(String jdbcUrl) {
        if (jdbcUrl == null || jdbcUrl.isBlank()) {
            throw new IllegalArgumentException("JDBC URL must not be blank");
        }
        this.jdbcUrl = jdbcUrl.trim();
        this.inMemory = isInMemoryUrl(this.jdbcUrl);
    }

    public static DatabaseManager fromConfig() {
        return new DatabaseManager(resolveJdbcUrl(Path.of(CONFIG_FILE_NAME)));
    }

    public static DatabaseManager forFile(Path dbFile) {
        if (dbFile == null) {
            throw new IllegalArgumentException("Database file path must not be null");
        }
        return new DatabaseManager(SQLITE_PREFIX + dbFile.toAbsolutePath());
    }

    public static DatabaseManager inMemory() {
        return new DatabaseManager(IN_MEMORY_URL);
    }

    static String resolveJdbcUrl(Path configFile) {
        String systemOverride = System.getProperty(DB_URL_PROPERTY);
        if (systemOverride != null && !systemOverride.isBlank()) {
            return systemOverride.trim();
        }
        if (configFile != null && Files.isRegularFile(configFile)) {
            Properties properties = new Properties();
            try (InputStream in = Files.newInputStream(configFile)) {
                properties.load(in);
                String configuredUrl = properties.getProperty("db.url");
                if (configuredUrl != null && !configuredUrl.isBlank()) {
                    return configuredUrl.trim();
                }
            } catch (IOException e) {
                throw new IllegalStateException("Failed to read " + configFile, e);
            }
        }
        return DEFAULT_DB_URL;
    }

    public String getJdbcUrl() {
        return this.jdbcUrl;
    }

    public boolean isInMemory() {
        return this.inMemory;
    }

    public synchronized void initializeSchema() {
        if (!this.inMemory) {
            execute(conn -> {
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("PRAGMA journal_mode = WAL;");
                    stmt.execute("PRAGMA synchronous = NORMAL;");
                }
            });
        }
        String schemaSql = loadSchemaSql();
        inTransaction(conn -> {
            try (Statement stmt = conn.createStatement()) {
                for (String rawStatement : schemaSql.split(";")) {
                    String sql = rawStatement.trim();
                    if (!sql.isEmpty()) {
                        stmt.execute(sql);
                    }
                }
            }
            ensureColumn(conn, "users", "restaurant_id", "TEXT");
            ensureColumn(conn, "users", "locked", "INTEGER NOT NULL DEFAULT 0");
            ensureColumn(conn, "restaurants", "manager_id", "TEXT");
            ensureColumn(conn, "orders", "driver_id", "TEXT REFERENCES users(user_id)");
            ensureColumn(conn, "orders", "discount_amount", "REAL NOT NULL DEFAULT 0.0");
        });
    }

    private static void ensureColumn(Connection conn, String table, String column, String definition)
            throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                if (column.equalsIgnoreCase(rs.getString("name"))) {
                    return;
                }
            }
        }
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        }
    }

    public void execute(SqlConsumer<Connection> action) {
        query(conn -> {
            action.accept(conn);
            return null;
        });
    }

    public synchronized <T> T query(SqlFunction<Connection, T> action) {
        Connection conn = null;
        try {
            conn = acquireConnection();
            return action.apply(conn);
        } catch (SQLException e) {
            throw new IllegalStateException("SQLite operation failed: " + e.getMessage(), e);
        } finally {
            releaseIfTransient(conn);
        }
    }

    public synchronized void inTransaction(SqlConsumer<Connection> action) {
        Connection conn = null;
        try {
            conn = acquireConnection();
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                action.accept(conn);
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    e.addSuppressed(rollbackEx);
                }
                throw e;
            } finally {
                try {
                    conn.setAutoCommit(previousAutoCommit);
                } catch (SQLException ignored) {
                    // Connection is closing or already failed.
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("SQLite transaction failed: " + e.getMessage(), e);
        } finally {
            releaseIfTransient(conn);
        }
    }

    public synchronized long getChangeVersion() {
        return query(DatabaseManager::readUserVersion);
    }

    public synchronized long inWriteTransaction(SqlConsumer<Connection> action) {
        Connection conn = null;
        try {
            conn = acquireConnection();
            if (this.inMemory) {
                boolean previousAutoCommit = conn.getAutoCommit();
                conn.setAutoCommit(false);
                try {
                    action.accept(conn);
                    long version = bumpUserVersion(conn);
                    conn.commit();
                    return version;
                } catch (SQLException | RuntimeException e) {
                    try {
                        conn.rollback();
                    } catch (SQLException rollbackEx) {
                        e.addSuppressed(rollbackEx);
                    }
                    throw e;
                } finally {
                    try {
                        conn.setAutoCommit(previousAutoCommit);
                    } catch (SQLException ignored) {
                        // Connection is closing or already failed.
                    }
                }
            }
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("BEGIN IMMEDIATE;");
            }
            try {
                action.accept(conn);
                long version = bumpUserVersion(conn);
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("COMMIT;");
                }
                return version;
            } catch (SQLException | RuntimeException e) {
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("ROLLBACK;");
                } catch (SQLException rollbackEx) {
                    e.addSuppressed(rollbackEx);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("SQLite write transaction failed: " + e.getMessage(), e);
        } finally {
            releaseIfTransient(conn);
        }
    }

    public static long readUserVersion(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA user_version;")) {
            return rs.next() ? rs.getLong(1) : 0L;
        }
    }

    private static long bumpUserVersion(Connection conn) throws SQLException {
        long nextVersion = readUserVersion(conn) + 1L;
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA user_version = " + nextVersion + ";");
        }
        return nextVersion;
    }

    @Override
    public synchronized void close() {
        if (this.sharedMemoryConnection != null) {
            try {
                this.sharedMemoryConnection.close();
            } catch (SQLException ignored) {
                // Ignore close failures on shutdown.
            } finally {
                this.sharedMemoryConnection = null;
            }
        }
    }

    private Connection acquireConnection() throws SQLException {
        if (this.inMemory) {
            if (this.sharedMemoryConnection == null || this.sharedMemoryConnection.isClosed()) {
                this.sharedMemoryConnection = openConfiguredConnection();
            }
            return this.sharedMemoryConnection;
        }
        ensureParentDirectoryExists();
        return openConfiguredConnection();
    }

    private Connection openConfiguredConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(this.jdbcUrl);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
            stmt.execute("PRAGMA busy_timeout = 5000;");
        }
        return conn;
    }

    private void releaseIfTransient(Connection conn) {
        if (!this.inMemory && conn != null) {
            try {
                conn.close();
            } catch (SQLException ignored) {
                // Ignore close errors after operation completes.
            }
        }
    }

    private void ensureParentDirectoryExists() {
        if (!this.jdbcUrl.startsWith(SQLITE_PREFIX)) {
            return;
        }
        String filePart = this.jdbcUrl.substring(SQLITE_PREFIX.length());
        int queryStart = filePart.indexOf('?');
        if (queryStart >= 0) {
            filePart = filePart.substring(0, queryStart);
        }
        if (filePart.isBlank() || ":memory:".equalsIgnoreCase(filePart) || filePart.startsWith("file::memory:")) {
            return;
        }
        Path parent = Path.of(filePart).toAbsolutePath().getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException e) {
                throw new IllegalStateException("Failed to create database directory: " + parent, e);
            }
        }
    }

    private static boolean isInMemoryUrl(String url) {
        return IN_MEMORY_URL.equalsIgnoreCase(url) || url.startsWith("jdbc:sqlite:file::memory:");
    }

    private static String loadSchemaSql() {
        try (InputStream in = DatabaseManager.class.getResourceAsStream(SCHEMA_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Schema resource not found: " + SCHEMA_RESOURCE);
            }
            String raw = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            StringBuilder cleaned = new StringBuilder();
            for (String line : raw.split("\\R")) {
                String trimmed = line.trim();
                if (!trimmed.startsWith("--")) {
                    cleaned.append(line).append('\n');
                }
            }
            return cleaned.toString();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read schema resource: " + SCHEMA_RESOURCE, e);
        }
    }
}
