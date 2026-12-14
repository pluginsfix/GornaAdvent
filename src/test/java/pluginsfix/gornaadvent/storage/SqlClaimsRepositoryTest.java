package pluginsfix.gornaadvent.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pluginsfix.gornaadvent.config.StorageSettings;
import pluginsfix.gornaadvent.config.StorageType;
import pluginsfix.gornaadvent.domain.ClaimRecord;
import pluginsfix.gornaadvent.domain.PlayerProgress;

import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

final class SqlClaimsRepositoryTest {

    @Test
    void persistsIdempotentClaimsAndResetsPlayer(@TempDir Path tempDir) {
        Path dbFile = tempDir.resolve("advent.db");
        StorageSettings settings = new StorageSettings(
                StorageType.SQLITE,
                dbFile,
                new StorageSettings.MysqlSettings("localhost", 3306, "gornaadvent", "root", "", 2, 3000L, false));

        try (SqlClaimsRepository repository = SqlClaimsRepository.create(settings)) {
            assertThat(repository.isAvailable()).isTrue();

            UUID playerId = UUID.randomUUID();
            assertThat(repository.loadProgress(playerId).claimedCount()).isZero();

            ClaimRecord record = new ClaimRecord(
                    playerId, 1, "coins-small", "Coins", Instant.ofEpochMilli(1700000000000L));
            assertThat(repository.insertClaimIfAbsent(record)).isTrue();
            assertThat(repository.insertClaimIfAbsent(record)).isFalse();

            PlayerProgress loaded = repository.loadProgress(playerId);
            assertThat(loaded.claimedCount()).isEqualTo(1);
            assertThat(loaded.claimFor(1)).contains(record);

            repository.resetPlayer(playerId);
            assertThat(repository.loadProgress(playerId).claimedCount()).isZero();
        }
    }
}
