package pluginsfix.gornaadvent.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import pluginsfix.gornaadvent.config.StorageSettings;
import pluginsfix.gornaadvent.config.StorageType;
import pluginsfix.gornaadvent.domain.ClaimRecord;
import pluginsfix.gornaadvent.domain.PlayerProgress;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SqlClaimsRepository implements AutoCloseable {

    private final HikariDataSource dataSource;
    private final StorageType storageType;
    private volatile boolean available;

    private SqlClaimsRepository(HikariDataSource dataSource, StorageType storageType) {
        this.dataSource = dataSource;
        this.storageType = storageType;
        this.available = true;
    }

    public static SqlClaimsRepository create(StorageSettings settings) {
        HikariConfig config = new HikariConfig();
        config.setPoolName("GornaAdvent-Pool");
        if (settings.type() == StorageType.SQLITE) {
            Path dbFile = settings.sqliteFile();
            try {
                Path parent = dbFile.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
            } catch (IOException e) {
                throw new StorageException("Failed to create SQLite directory", e);
            }
            config.setJdbcUrl("jdbc:sqlite:" + dbFile.toAbsolutePath());
            config.setMaximumPoolSize(1);
            config.setConnectionTestQuery("SELECT 1");
            config.setConnectionInitSql("PRAGMA journal_mode=WAL; PRAGMA synchronous=NORMAL; PRAGMA busy_timeout=5000;");
        } else {
            StorageSettings.MysqlSettings mysql = settings.mysql();
            config.setJdbcUrl("jdbc:mysql://" + mysql.host() + ":" + mysql.port() + "/" + mysql.database()
                    + "?useSSL=" + mysql.useSsl() + "&characterEncoding=utf8&useUnicode=true");
            config.setUsername(mysql.username());
            config.setPassword(mysql.password());
            config.setMaximumPoolSize(mysql.poolSize());
            config.setConnectionTimeout(mysql.connectTimeoutMillis());
        }
        HikariDataSource ds = new HikariDataSource(config);
        try {
            new SchemaMigrator(ds, settings).migrate();
            return new SqlClaimsRepository(ds, settings.type());
        } catch (RuntimeException e) {
            ds.close();
            throw e;
        }
    }

    public boolean isAvailable() {
        return available && !dataSource.isClosed();
    }

    public PlayerProgress loadProgress(UUID playerId) {
        String sql = "SELECT day_number, reward_id, reward_title, claimed_at FROM advent_claims WHERE player_id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, playerId.toString());
            Map<Integer, ClaimRecord> claims = new HashMap<>();
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    int day = rs.getInt("day_number");
                    String rewardId = rs.getString("reward_id");
                    String rewardTitle = rs.getString("reward_title");
                    Instant claimedAt = Instant.ofEpochMilli(rs.getLong("claimed_at"));
                    claims.put(day, new ClaimRecord(playerId, day, rewardId, rewardTitle, claimedAt));
                }
            }
            available = true;
            return new PlayerProgress(playerId, claims);
        } catch (SQLException e) {
            available = false;
            throw new StorageException("Failed to load progress for " + playerId, e);
        }
    }

    public boolean insertClaimIfAbsent(ClaimRecord record) {
        String sql = storageType == StorageType.SQLITE
                ? "INSERT OR IGNORE INTO advent_claims (player_id, day_number, reward_id, reward_title, claimed_at) VALUES (?, ?, ?, ?, ?)"
                : "INSERT IGNORE INTO advent_claims (player_id, day_number, reward_id, reward_title, claimed_at) VALUES (?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, record.playerId().toString());
            statement.setInt(2, record.dayNumber());
            statement.setString(3, record.rewardId());
            statement.setString(4, record.rewardTitle());
            statement.setLong(5, record.claimedAt().toEpochMilli());
            int affected = statement.executeUpdate();
            available = true;
            return affected > 0;
        } catch (SQLException e) {
            available = false;
            throw new StorageException("Failed to insert claim for " + record.playerId(), e);
        }
    }

    public void resetPlayer(UUID playerId) {
        String sql = "DELETE FROM advent_claims WHERE player_id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, playerId.toString());
            statement.executeUpdate();
            available = true;
        } catch (SQLException e) {
            available = false;
            throw new StorageException("Failed to reset progress for " + playerId, e);
        }
    }

    @Override
    public void close() {
        available = false;
        dataSource.close();
    }
}
