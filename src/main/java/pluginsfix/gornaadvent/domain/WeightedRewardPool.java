package pluginsfix.gornaadvent.domain;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.random.RandomGenerator;

public final class WeightedRewardPool {

    private final List<RewardEntry> entries;
    private final int totalWeight;

    public WeightedRewardPool(List<RewardEntry> entries) {
        Objects.requireNonNull(entries, "entries");
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("Reward pool must contain at least one entry");
        }
        this.entries = List.copyOf(entries);
        int sum = 0;
        for (RewardEntry entry : this.entries) {
            sum = Math.addExact(sum, entry.weight());
        }
        this.totalWeight = sum;
    }

    public RewardEntry roll(RandomGenerator random) {
        int target = random.nextInt(totalWeight);
        int cumulative = 0;
        for (RewardEntry entry : entries) {
            cumulative += entry.weight();
            if (target < cumulative) {
                return entry;
            }
        }
        return entries.get(entries.size() - 1);
    }

    public String formattedChance(RewardEntry entry) {
        double percent = (entry.weight() * 100.0) / totalWeight;
        return String.format(Locale.US, "%.1f", percent);
    }

    public List<RewardEntry> entries() {
        return entries;
    }
}
