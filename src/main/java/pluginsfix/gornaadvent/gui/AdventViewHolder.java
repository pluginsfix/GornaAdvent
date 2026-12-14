package pluginsfix.gornaadvent.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;
import pluginsfix.gornaadvent.domain.RewardPoolType;

import java.util.Map;

public interface AdventViewHolder extends InventoryHolder {

    final class CalendarHolder implements AdventViewHolder {

        private final Map<Integer, Integer> slotDays;
        private Inventory inventory;

        public CalendarHolder(Map<Integer, Integer> slotDays) {
            this.slotDays = Map.copyOf(slotDays);
        }

        public void bind(Inventory inventory) {
            this.inventory = inventory;
        }

        public Map<Integer, Integer> slotDays() {
            return slotDays;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }

    final class RewardsPreviewHolder implements AdventViewHolder {

        private final RewardPoolType poolType;
        private Inventory inventory;

        public RewardsPreviewHolder(RewardPoolType poolType) {
            this.poolType = poolType;
        }

        public void bind(Inventory inventory) {
            this.inventory = inventory;
        }

        public RewardPoolType poolType() {
            return poolType;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }
}
