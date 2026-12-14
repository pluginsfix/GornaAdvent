package pluginsfix.gornaadvent.domain;

public enum RewardRarity {
    COMMON(30),
    RARE(15),
    EPIC(7),
    LEGENDARY(3);

    private final int defaultWeight;

    RewardRarity(int defaultWeight) {
        this.defaultWeight = defaultWeight;
    }

    public int defaultWeight() {
        return defaultWeight;
    }

    public static RewardRarity fromWeightShare(double share) {
        if (share >= 0.15) {
            return COMMON;
        }
        if (share >= 0.08) {
            return RARE;
        }
        if (share >= 0.04) {
            return EPIC;
        }
        return LEGENDARY;
    }
}
