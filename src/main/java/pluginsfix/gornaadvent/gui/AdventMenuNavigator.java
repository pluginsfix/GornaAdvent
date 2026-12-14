package pluginsfix.gornaadvent.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import pluginsfix.gornaadvent.advent.AdventService;
import pluginsfix.gornaadvent.config.AdventConfig;
import pluginsfix.gornaadvent.domain.CalendarPolicy;
import pluginsfix.gornaadvent.domain.ClaimRecord;
import pluginsfix.gornaadvent.domain.DayState;
import pluginsfix.gornaadvent.domain.PlayerProgress;
import pluginsfix.gornaadvent.domain.RewardEntry;
import pluginsfix.gornaadvent.domain.RewardPoolType;
import pluginsfix.gornaadvent.domain.WeightedRewardPool;
import pluginsfix.gornaadvent.text.Messages;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class AdventMenuNavigator {

    private static final int[] DAY_SLOTS = {
            1, 2, 3, 4, 5, 6, 7,
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            39, 41
    };

    private static final int[] PREVIEW_INNER_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };

    private final AdventService adventService;

    public AdventMenuNavigator(AdventService adventService) {
        this.adventService = adventService;
    }

    public void openCalendar(Player player) {
        adventService.withProgressAsync(player, progress -> renderCalendar(player, progress));
    }

    public void renderCalendar(Player player, PlayerProgress progress) {
        AdventConfig config = adventService.config();
        CalendarPolicy policy = config.policy();
        Messages messages = adventService.messages();
        ZonedDateTime now = ZonedDateTime.now(policy.zoneId());
        int totalDays = Math.min(policy.totalDays(), DAY_SLOTS.length);

        Map<Integer, Integer> slotDays = new HashMap<>();
        for (int i = 0; i < totalDays; i++) {
            slotDays.put(DAY_SLOTS[i], i + 1);
        }

        AdventViewHolder.CalendarHolder holder = new AdventViewHolder.CalendarHolder(slotDays);
        Inventory inventory = Bukkit.createInventory(
                holder,
                54,
                messages.guiTitle("calendar", Map.of("claimed", Integer.toString(progress.claimedCount()))));
        holder.bind(inventory);

        fillFramedBackground(inventory, 54);

        HeadIcon normalAvailableIcon = messages.button("gift-normal-available").icon();
        HeadIcon specialAvailableIcon = messages.button("gift-special-available").icon();
        HeadIcon claimedIcon = messages.button("gift-claimed").icon();
        HeadIcon lockedIcon = messages.button("gift-locked").icon();
        HeadIcon missedIcon = messages.button("gift-missed").icon();

        for (int i = 0; i < totalDays; i++) {
            int day = i + 1;
            int slot = DAY_SLOTS[i];
            DayState state = policy.evaluateDay(progress, day, now);
            RewardPoolType pool = policy.poolForDay(day);
            boolean special = pool != RewardPoolType.NORMAL;

            ItemStack item = switch (state) {
                case AVAILABLE -> {
                    String prefix = special ? "day-available-special" : "day-available";
                    Map<String, String> placeholders = Map.of(
                            "day", Integer.toString(day),
                            "pool", messages.poolLabel(pool));
                    HeadIcon icon = special ? specialAvailableIcon : normalAvailableIcon;
                    yield icon.build(
                            messages.renderLine(messages.rawGuiString(prefix + ".name"), placeholders),
                            messages.renderLore(messages.rawGuiList(prefix + ".lore"), placeholders),
                            true);
                }
                case CLAIMED -> {
                    ClaimRecord record = progress.claimFor(day).orElse(null);
                    Map<String, String> placeholders = Map.of(
                            "day", Integer.toString(day),
                            "reward", record != null ? record.rewardTitle() : "",
                            "date", record != null ? messages.formatTimestamp(record.claimedAt()) : "");
                    yield claimedIcon.build(
                            messages.renderLine(messages.rawGuiString("day-claimed.name"), placeholders),
                            messages.renderLore(messages.rawGuiList("day-claimed.lore"), placeholders),
                            false);
                }
                case LOCKED -> {
                    Duration until = policy.timeUntilUnlock(progress, day, now);
                    Map<String, String> placeholders = Map.of(
                            "day", Integer.toString(day),
                            "pool", messages.poolLabel(pool),
                            "time", messages.formatDuration(until));
                    yield lockedIcon.build(
                            messages.renderLine(messages.rawGuiString("day-locked.name"), placeholders),
                            messages.renderLore(messages.rawGuiList("day-locked.lore"), placeholders),
                            false);
                }
                case MISSED -> {
                    Map<String, String> placeholders = Map.of("day", Integer.toString(day));
                    yield missedIcon.build(
                            messages.renderLine(messages.rawGuiString("day-missed.name"), placeholders),
                            messages.renderLore(messages.rawGuiList("day-missed.lore"), placeholders),
                            false);
                }
            };
            item.setAmount(Math.min(64, day));
            inventory.setItem(slot, item);
        }

        Optional<Duration> countdown = policy.nextUnlockCountdown(progress, now);
        String nextTime = countdown
                .map(d -> d.isZero() ? messages.readyNowLabel() : messages.formatDuration(d))
                .orElseGet(messages::allCompletedLabel);

        inventory.setItem(48, buildButton("progress-info", Map.of(
                "claimed", Integer.toString(progress.claimedCount()),
                "total", Integer.toString(policy.totalDays()),
                "next_time", nextTime)));
        inventory.setItem(50, buildButton("rewards-preview", Map.of()));
        player.openInventory(inventory);
    }

    public void openRewardsPreview(Player player, RewardPoolType poolType) {
        Messages messages = adventService.messages();
        WeightedRewardPool pool = adventService.config().pool(poolType);
        AdventViewHolder.RewardsPreviewHolder holder = new AdventViewHolder.RewardsPreviewHolder(poolType);
        Inventory inventory = Bukkit.createInventory(
                holder,
                45,
                messages.guiTitle("rewards", Map.of("pool", messages.poolLabel(poolType))));
        holder.bind(inventory);

        fillFramedBackground(inventory, 45);

        String entryName = messages.rawGuiString("reward-preview-entry.name");
        List<String> entryLore = messages.rawGuiList("reward-preview-entry.lore");
        List<RewardEntry> entries = pool.entries();

        for (int i = 0; i < entries.size() && i < PREVIEW_INNER_SLOTS.length; i++) {
            RewardEntry entry = entries.get(i);
            Material mat = Material.matchMaterial(entry.iconMaterial());
            if (mat == null || mat.isAir()) {
                mat = Material.CHEST;
            }
            Map<String, String> placeholders = Map.of(
                    "reward", messages.rewardName(entry.id()),
                    "rarity", messages.rarityLabel(entry.rarity()),
                    "chance", pool.formattedChance(entry),
                    "money", messages.formatMoney(entry.money()));
            HeadIcon icon = new HeadIcon(mat, "");
            boolean glow = entry.rarity().ordinal() >= 2;
            inventory.setItem(
                    PREVIEW_INNER_SLOTS[i],
                    icon.build(
                            messages.renderLine(entryName, placeholders),
                            messages.renderLore(entryLore, placeholders),
                            glow));
        }

        inventory.setItem(39, buildButton("pool-switcher", Map.of("pool", messages.poolLabel(poolType))));
        inventory.setItem(41, buildButton("back-to-calendar", Map.of()));
        player.openInventory(inventory);
    }

    public static void closeAllOpenMenus() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Inventory top = player.getOpenInventory().getTopInventory();
            if (top.getHolder() instanceof AdventViewHolder) {
                player.closeInventory();
            }
        }
    }

    private void fillFramedBackground(Inventory inventory, int size) {
        ItemStack filler = createSilentPane(adventService.config().fillerMaterial());
        ItemStack accent = createSilentPane(adventService.config().accentFillerMaterial());
        for (int i = 0; i < size; i++) {
            inventory.setItem(i, filler);
        }
        inventory.setItem(0, accent);
        inventory.setItem(8, accent);
        inventory.setItem(size - 9, accent);
        inventory.setItem(size - 1, accent);
    }

    private ItemStack buildButton(String key, Map<String, String> placeholders) {
        Messages messages = adventService.messages();
        Messages.ButtonTemplate template = messages.button(key);
        return template.icon().build(
                messages.renderLine(template.name(), placeholders),
                messages.renderLore(template.lore(), placeholders),
                false);
    }

    private ItemStack createSilentPane(Material material) {
        ItemStack pane = new ItemStack(material);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.empty().decoration(TextDecoration.ITALIC, false));
            meta.setHideTooltip(true);
            pane.setItemMeta(meta);
        }
        return pane;
    }
}
