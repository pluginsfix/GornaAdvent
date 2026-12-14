package pluginsfix.gornaadvent.storage;

import pluginsfix.gornaadvent.config.StorageSettings;
import pluginsfix.gornaadvent.config.StorageType;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;

public final class SchemaMigrator {

    private static final int LATEST_VERSION = 1;

    private final DataSource dataSource;
    private final StorageSettings settings;

    public SchemaMigrator(DataSource dataSource, StorageSettings settings) {
        this.dataSource = dataSource;
        this.settings = settings;
    }

    public void migrate() {
        int currentVersion = readCurrentVersion();
        if (currentVersion >= LATEST_VERSION) {
            return;
        }
        if (settings.type() == StorageType.SQLITE && currentVersion > 0) {
            backupSqliteFile(currentVersion);
        }
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                if (currentVersion < 1) {
                    applyV1(connection);
                    recordVersion(connection, 1);
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw new StorageException("Failed to apply GornaAdvent database migration", e);
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new StorageException("Unable to open connection for schema migration", e);
        }
    }

    private int readCurrentVersion() {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS schema_migrations (version INT PRIMARY KEY, applied_at BIGINT NOT NULL)");
            try (ResultSet rs = statement.executeQuery("SELECT COALESCE(MAX(version), 0) FROM schema_migrations")) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new StorageException("Failed to inspect schema_migrations", e);
        }
    }

    private void backupSqliteFile(int version) {
        Path dbFile = settings.sqliteFile();
        if (!Files.exists(dbFile)) {
            return;
        }
        Path backup = dbFile.resolveSibling(dbFile.getFileName() + ".v" + version + ".bak");
        try {
            Files.copy(dbFile, backup, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new StorageException("Failed to backup SQLite database before migration", e);
        }
    }

    private void applyV1(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS advent_claims ("
                            + "player_id VARCHAR(36) NOT NULL, "
                            + "day_number INT NOT NULL, "
                            + "reward_id VARCHAR(64) NOT NULL, "
                            + "reward_title VARCHAR(255) NOT NULL, "
                            + "claimed_at BIGINT NOT NULL, "
                            + "PRIMARY KEY (player_id, day_number))");
            statement.executeUpdate(
                    "CREATE INDEX IF NOT EXISTS idx_advent_claims_player ON advent_claims (player_id)");
        }
    }

    private void recordVersion(Connection connection, int version) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO schema_migrations (version, applied_at) VALUES (?, ?)")) {
            statement.setInt(1, version);
            statement.setLong(2, Instant.now().toEpochMilli());
            statement.executeUpdate();
        }
    }
}
