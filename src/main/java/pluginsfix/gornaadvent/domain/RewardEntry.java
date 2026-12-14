package pluginsfix.gornaadvent.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public record RewardEntry(
        String id,
        String iconMaterial,
        RewardRarity rarity,
        int weight,
        BigDecimal money,
        boolean broadcast,
        List<ItemGrant> items,
        List<String> commands) {

    public RewardEntry {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(iconMaterial, "iconMaterial");
        Objects.requireNonNull(rarity, "rarity");
        Objects.requireNonNull(money, "money");
        if (weight <= 0) {
            throw new IllegalArgumentException("weight must be > 0 for reward " + id);
        }
        items = items == null ? List.of() : List.copyOf(items);
        commands = commands == null ? List.of() : List.copyOf(commands);
    }

    public int requiredInventorySlots() {
        int slots = 0;
        for (ItemGrant grant : items) {
            slots += Math.max(1, (grant.amount() + 63) / 64);
        }
        return slots;
    }

    public record ItemGrant(String materialName, int amount) {
        public ItemGrant {
            Objects.requireNonNull(materialName, "materialName");
            if (amount <= 0) {
                throw new IllegalArgumentException("amount must be > 0");
            }
        }
    }
}
