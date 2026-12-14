package pluginsfix.gornaadvent.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import pluginsfix.gornaadvent.advent.AdventService;
import pluginsfix.gornaadvent.gui.AdventMenuNavigator;
import pluginsfix.gornaadvent.gui.AdventViewHolder;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AdventMenuListener implements Listener {

    private static final String PERM_USE = "gornaadvent.use";

    private final AdventService adventService;
    private final AdventMenuNavigator navigator;
    private final Map<UUID, Long> lastClickMillis = new ConcurrentHashMap<>();

    public AdventMenuListener(AdventService adventService, AdventMenuNavigator navigator) {
        this.adventService = adventService;
        this.navigator = navigator;
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory topInventory = event.getView().getTopInventory();
        if (!(topInventory.getHolder() instanceof AdventViewHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(topInventory)) {
            return;
        }
        if (isDebounced(player.getUniqueId())) {
            return;
        }
        if (!player.hasPermission(PERM_USE)) {
            adventService.messages().send(player, "no-permission");
            player.closeInventory();
            return;
        }
        int slot = event.getRawSlot();
        if (holder instanceof AdventViewHolder.CalendarHolder calendarHolder) {
            handleCalendarClick(player, calendarHolder, slot);
        } else if (holder instanceof AdventViewHolder.RewardsPreviewHolder previewHolder) {
            handlePreviewClick(player, previewHolder, slot);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof AdventViewHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastClickMillis.remove(event.getPlayer().getUniqueId());
    }

    private void handleCalendarClick(Player player, AdventViewHolder.CalendarHolder holder, int slot) {
        if (slot == 50) {
            adventService.messages().playGuiSound(player, "switch");
            navigator.openRewardsPreview(player, pluginsfix.gornaadvent.domain.RewardPoolType.NORMAL);
            return;
        }
        Integer day = holder.slotDays().get(slot);
        if (day == null) {
            return;
        }
        adventService.claimDay(player, day, () -> {
            if (player.isOnline()
                    && player.getOpenInventory().getTopInventory().getHolder() instanceof AdventViewHolder.CalendarHolder) {
                navigator.renderCalendar(player, adventService.cachedProgress(player.getUniqueId()));
            }
        });
    }

    private void handlePreviewClick(Player player, AdventViewHolder.RewardsPreviewHolder holder, int slot) {
        if (slot == 39) {
            adventService.messages().playGuiSound(player, "switch");
            navigator.openRewardsPreview(player, holder.poolType().next());
            return;
        }
        if (slot == 41) {
            adventService.messages().playGuiSound(player, "switch");
            navigator.openCalendar(player);
        }
    }

    private boolean isDebounced(UUID playerId) {
        long now = System.currentTimeMillis();
        long debounce = adventService.config().clickDebounceMillis();
        Long previous = lastClickMillis.get(playerId);
        if (previous != null && (now - previous) < debounce) {
            return true;
        }
        lastClickMillis.put(playerId, now);
        return false;
    }
}
