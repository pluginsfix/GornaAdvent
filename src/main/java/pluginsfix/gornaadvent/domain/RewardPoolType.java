package pluginsfix.gornaadvent.domain;

public enum RewardPoolType {
    NORMAL,
    MILESTONE,
    FINALE;

    public RewardPoolType next() {
        RewardPoolType[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
