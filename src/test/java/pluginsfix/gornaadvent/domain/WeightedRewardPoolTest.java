package pluginsfix.gornaadvent.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

final class WeightedRewardPoolTest {

    @Test
    void rollsEntriesAndFormatsChance() {
        RewardEntry common = new RewardEntry(
                "common", "GOLD_INGOT", RewardRarity.COMMON, 75, BigDecimal.TEN, false, List.of(), List.of());
        RewardEntry rare = new RewardEntry(
                "rare", "DIAMOND", RewardRarity.RARE, 25, BigDecimal.ZERO, false, List.of(), List.of());
        WeightedRewardPool pool = new WeightedRewardPool(List.of(common, rare));

        assertThat(pool.formattedChance(common)).isEqualTo("75.0");
        assertThat(pool.formattedChance(rare)).isEqualTo("25.0");

        Random rng = new Random(42L);
        int commonHits = 0;
        for (int i = 0; i < 1000; i++) {
            if (pool.roll(rng).id().equals("common")) {
                commonHits++;
            }
        }
        assertThat(commonHits).isBetween(680, 820);
    }

    @Test
    void rejectsEmptyPool() {
        assertThatThrownBy(() -> new WeightedRewardPool(List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
