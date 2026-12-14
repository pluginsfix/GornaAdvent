package pluginsfix.gornaadvent.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pluginsfix.gornaadvent.domain.RewardEntry;
import pluginsfix.gornaadvent.domain.RewardPoolType;
import pluginsfix.gornaadvent.domain.RewardRarity;

import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

final class AdventConfigTest {

    @Test
    void resolvesEnvPasswordAndAutoSeasonStartDate(@TempDir Path tempDir) {
        Map<String, String> env = Map.of("GORNAADVENT_MYSQL_PASSWORD", "s3cr3t");
        assertThat(AdventConfig.resolvePassword("${GORNAADVENT_MYSQL_PASSWORD}", env::get)).isEqualTo("s3cr3t");
        assertThat(AdventConfig.resolvePassword("", env::get)).isEqualTo("s3cr3t");
        assertThat(AdventConfig.resolvePassword("${MISSING_VAR}", env::get)).isEmpty();

        assertThat(AdventConfig.resolveSeasonStartDate("auto", LocalDate.of(2026, 12, 14), 30))
                .isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(AdventConfig.resolveSeasonStartDate("auto", LocalDate.of(2026, 12, 29), 30))
                .isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(AdventConfig.resolveSeasonStartDate("12-01", LocalDate.of(2027, 1, 10), 30))
                .isEqualTo(LocalDate.of(2027, 12, 1));
        assertThat(AdventConfig.resolveSeasonStartDate("12-15", LocalDate.of(2027, 1, 5), 30))
                .isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(AdventConfig.resolveSeasonStartDate("2026-12-05", LocalDate.of(2026, 12, 14), 30))
                .isEqualTo(LocalDate.of(2026, 12, 5));

        YamlConfiguration bundled = YamlConfiguration.loadConfiguration(new InputStreamReader(
                AdventConfig.class.getClassLoader().getResourceAsStream("config.yml"),
                StandardCharsets.UTF_8));
        AdventConfig config = AdventConfig.parse(
                bundled, tempDir, env::get, zone -> LocalDate.of(2026, 12, 14));
        assertThat(config.storage().mysql().password()).isEqualTo("s3cr3t");
        assertThat(config.policy().seasonStartDate()).isEqualTo(LocalDate.of(2026, 12, 1));

        RewardEntry milestoneTreasury = config.pool(RewardPoolType.MILESTONE).entries().stream()
                .filter(e -> e.id().equals("milestone-treasury"))
                .findFirst()
                .orElseThrow();
        assertThat(milestoneTreasury.money()).isEqualByComparingTo(BigDecimal.valueOf(2500.0));
    }

    @Test
    void derivesRarityOrWeightAndRejectsDesync(@TempDir Path tempDir) {
        YamlConfiguration autoDerived = new YamlConfiguration();
        populateBase(autoDerived);
        autoDerived.set("rewards.normal.common-only-weight.icon", "GOLD_INGOT");
        autoDerived.set("rewards.normal.common-only-weight.weight", 80);
        autoDerived.set("rewards.normal.legendary-only-rarity.icon", "NETHER_STAR");
        autoDerived.set("rewards.normal.legendary-only-rarity.rarity", "LEGENDARY");

        AdventConfig parsed = AdventConfig.parse(
                autoDerived, tempDir, k -> "", z -> LocalDate.of(2026, 12, 14));
        RewardEntry derivedRarity = parsed.pool(RewardPoolType.NORMAL).entries().stream()
                .filter(e -> e.id().equals("common-only-weight"))
                .findFirst()
                .orElseThrow();
        RewardEntry derivedWeight = parsed.pool(RewardPoolType.NORMAL).entries().stream()
                .filter(e -> e.id().equals("legendary-only-rarity"))
                .findFirst()
                .orElseThrow();
        assertThat(derivedRarity.rarity()).isEqualTo(RewardRarity.COMMON);
        assertThat(derivedWeight.weight()).isEqualTo(RewardRarity.LEGENDARY.defaultWeight());

        YamlConfiguration desynced = new YamlConfiguration();
        populateBase(desynced);
        desynced.set("rewards.normal.bad-common.icon", "DIRT");
        desynced.set("rewards.normal.bad-common.rarity", "COMMON");
        desynced.set("rewards.normal.bad-common.weight", 5);
        desynced.set("rewards.normal.bad-legendary.icon", "BEACON");
        desynced.set("rewards.normal.bad-legendary.rarity", "LEGENDARY");
        desynced.set("rewards.normal.bad-legendary.weight", 50);

        assertThatThrownBy(() -> AdventConfig.parse(
                desynced, tempDir, k -> "", z -> LocalDate.of(2026, 12, 14)))
                .isInstanceOf(ConfigException.class)
                .hasMessageContaining("Inconsistent rarity/weight");
    }

    private static void populateBase(YamlConfiguration yaml) {
        yaml.set("storage.type", "sqlite");
        yaml.set("storage.sqlite-file", "advent.db");
        yaml.set("storage.mysql.host", "localhost");
        yaml.set("storage.mysql.database", "gornaadvent");
        yaml.set("storage.mysql.username", "root");
        yaml.set("calendar.mode", "PERSONAL_STREAK");
        yaml.set("calendar.timezone", "Europe/Moscow");
        yaml.set("calendar.season-start-date", "auto");
        yaml.set("rewards.milestone.m1.icon", "DIAMOND");
        yaml.set("rewards.milestone.m1.rarity", "EPIC");
        yaml.set("rewards.finale.f1.icon", "BEACON");
        yaml.set("rewards.finale.f1.rarity", "LEGENDARY");
    }
}
