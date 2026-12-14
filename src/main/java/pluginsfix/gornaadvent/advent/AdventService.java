package pluginsfix.gornaadvent.advent;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import pluginsfix.gornaadvent.config.AdventConfig;
import pluginsfix.gornaadvent.domain.CalendarPolicy;
import pluginsfix.gornaadvent.domain.ClaimRecord;
import pluginsfix.gornaadvent.domain.DayState;
import pluginsfix.gornaadvent.domain.PlayerProgress;
import pluginsfix.gornaadvent.domain.RewardEntry;
import pluginsfix.gornaadvent.domain.RewardPoolType;
import pluginsfix.gornaadvent.hook.VaultEconomyHook;
import pluginsfix.gornaadvent.platform.TaskScheduler;
import pluginsfix.gornaadvent.storage.SqlClaimsRepository;
import pluginsfix.gornaadvent.storage.StorageException;
import pluginsfix.gornaadvent.text.Messages;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class AdventService {

    private final Map<UUID, PlayerProgress> progressCache = new ConcurrentHashMap<>();
    private final Set<String> inFlightClaims = ConcurrentHashMap.newKeySet();
    private final SqlClaimsRepository repository;
    private final VaultEconomyHook economyHook;
    private final TaskScheduler scheduler;
    private final Messages messages;
    private final Logger logger;
    private volatile AdventConfig config;

    public AdventService(
            AdventConfig config,
            Messages messages,
            SqlClaimsRepository repository,
            VaultEconomyHook economyHook,
            TaskScheduler scheduler,
            Logger logger) {
        this.config = config;
        this.messages = messages;
        this.repository = repository;
        this.economyHook = economyHook;
        this.scheduler = scheduler;
        this.logger = logger;
    }

    public void reloadConfig(AdventConfig newConfig) {
        this.config = newConfig;
    }

    public AdventConfig config() {
        return config;
    }

    public Messages messages() {
        return messages;
    }

    public PlayerProgress cachedProgress(UUID playerId) {
        return progressCache.getOrDefault(playerId, PlayerProgress.empty(playerId));
    }

    public void loadPlayerOnJoin(Player player) {
        UUID playerId = player.getUniqueId();
        scheduler.runAsync(() -> {
            try {
                PlayerProgress progress = repository.loadProgress(playerId);
                progressCache.put(playerId, progress);
                if (!config.joinReminderEnabled()) {
                    return;
                }
                ZonedDateTime now = ZonedDateTime.now(config.policy().zoneId());
                Optional<Integer> availableDay = config.policy().findAvailableDay(progress, now);
                availableDay.ifPresent(day -> scheduler.runForPlayer(player, () -> {
                    if (player.isOnline()) {
                        messages.send(player, "join-gift-available", Map.of("day", Integer.toString(day)));
                    }
                }));
            } catch (StorageException e) {
                logger.log(Level.WARNING, "Failed to load advent progress on join for " + playerId, e);
            }
        });
    }

    public void handlePlayerQuit(UUID playerId) {
        progressCache.remove(playerId);
    }

    public void withProgressAsync(Player player, Consumer<PlayerProgress> consumer) {
        UUID playerId = player.getUniqueId();
        PlayerProgress cached = progressCache.get(playerId);
        if (cached != null) {
            consumer.accept(cached);
            return;
        }
        if (!repository.isAvailable()) {
            messages.send(player, "storage-unavailable");
            return;
        }
        scheduler.runAsync(() -> {
            try {
                PlayerProgress loaded = repository.loadProgress(playerId);
                progressCache.put(playerId, loaded);
                scheduler.runForPlayer(player, () -> {
                    if (player.isOnline()) {
                        consumer.accept(loaded);
                    }
                });
            } catch (StorageException e) {
                logger.log(Level.WARNING, "Failed to load advent progress for " + playerId, e);
                scheduler.runForPlayer(player, () -> {
                    if (player.isOnline()) {
                        messages.send(player, "storage-unavailable");
                    }
                });
            }
        });
    }

    public void claimDay(Player player, int dayNumber, Runnable onMenuRefresh) {
        UUID playerId = player.getUniqueId();
        if (!repository.isAvailable()) {
            messages.send(player, "storage-unavailable");
            return;
        }
        CalendarPolicy policy = config.policy();
        if (dayNumber < 1 || dayNumber > policy.totalDays()) {
            return;
        }
        PlayerProgress progress = progressCache.get(playerId);
        if (progress == null) {
            withProgressAsync(player, loaded -> claimDay(player, dayNumber, onMenuRefresh));
            return;
        }
        ZonedDateTime now = ZonedDateTime.now(policy.zoneId());
        DayState state = policy.evaluateDay(progress, dayNumber, now);
        switch (state) {
            case CLAIMED -> {
                messages.send(player, "day-already-claimed", Map.of("day", Integer.toString(dayNumber)));
                return;
            }
            case MISSED -> {
                messages.send(player, "day-missed", Map.of("day", Integer.toString(dayNumber)));
                return;
            }
            case LOCKED -> {
                Optional<Integer> available = policy.findAvailableDay(progress, now);
                if (available.isPresent() && available.get() != dayNumber) {
                    messages.send(player, "claim-previous-first", Map.of(
                            "next_day", Integer.toString(available.get())));
                } else {
                    Duration until = policy.timeUntilUnlock(progress, dayNumber, now);
                    messages.send(player, "day-locked", Map.of(
                            "day", Integer.toString(dayNumber),
                            "time", messages.formatDuration(until)));
                }
                return;
            }
            case AVAILABLE -> {
            }
        }

        RewardPoolType poolType = policy.poolForDay(dayNumber);
        RewardEntry reward = config.pool(poolType).roll(ThreadLocalRandom.current());
        int requiredSlots = reward.requiredInventorySlots();
        if (requiredSlots > 0 && countEmptyStorageSlots(player) < requiredSlots) {
            messages.send(player, "inventory-full", Map.of("slots", Integer.toString(requiredSlots)));
            return;
        }

        String claimKey = playerId + ":" + dayNumber;
        if (!inFlightClaims.add(claimKey)) {
            return;
        }

        String rewardTitle = messages.rewardName(reward.id());
        ClaimRecord record = new ClaimRecord(playerId, dayNumber, reward.id(), rewardTitle, Instant.now());

        scheduler.runAsync(() -> {
            try {
                boolean inserted = repository.insertClaimIfAbsent(record);
                if (!inserted) {
                    PlayerProgress refreshed = repository.loadProgress(playerId);
                    progressCache.put(playerId, refreshed);
                    scheduler.runForPlayer(player, () -> {
                        if (player.isOnline()) {
                            messages.send(player, "day-already-claimed", Map.of("day", Integer.toString(dayNumber)));
                            if (onMenuRefresh != null) {
                                onMenuRefresh.run();
                            }
                        }
                    });
                    return;
                }
                progressCache.compute(playerId, (id, current) ->
                        (current == null ? PlayerProgress.empty(id) : current).withClaim(record));
                scheduler.runForPlayer(player, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    grantRewardToPlayer(player, reward);
                    String rarityLabel = messages.rarityLabel(reward.rarity());
                    messages.send(player, "gift-claimed", Map.of(
                            "day", Integer.toString(dayNumber),
                            "reward", rewardTitle,
                            "rarity", rarityLabel));
                    if (reward.broadcast()) {
                        messages.broadcast("gift-broadcast", Map.of(
                                "player", player.getName(),
                                "day", Integer.toString(dayNumber),
                                "reward", rewardTitle,
                                "rarity", rarityLabel));
                    }
                    if (onMenuRefresh != null) {
                        onMenuRefresh.run();
                    }
                });
            } catch (StorageException e) {
                logger.log(Level.WARNING, "Failed to persist claim for " + playerId + " day " + dayNumber, e);
                scheduler.runForPlayer(player, () -> {
                    if (player.isOnline()) {
                        messages.send(player, "storage-unavailable");
                    }
                });
            } finally {
                inFlightClaims.remove(claimKey);
            }
        });
    }

    public void resetPlayerProgress(UUID targetId, Runnable onDone) {
        scheduler.runAsync(() -> {
            try {
                repository.resetPlayer(targetId);
                progressCache.put(targetId, PlayerProgress.empty(targetId));
                if (onDone != null) {
                    scheduler.runGlobal(onDone);
                }
            } catch (StorageException e) {
                logger.log(Level.WARNING, "Failed to reset progress for " + targetId, e);
            }
        });
    }

    private void grantRewardToPlayer(Player player, RewardEntry reward) {
        if (reward.money().compareTo(BigDecimal.ZERO) > 0) {
            economyHook.getEconomy().ifPresent(econ -> econ.depositPlayer(player, reward.money().doubleValue()));
        }
        for (RewardEntry.ItemGrant grant : reward.items()) {
            Material material = Material.matchMaterial(grant.materialName());
            if (material == null || material.isAir()) {
                logger.warning("Unknown reward material: " + grant.materialName());
                continue;
            }
            int remaining = grant.amount();
            while (remaining > 0) {
                int stackSize = Math.min(material.getMaxStackSize(), remaining);
                Map<Integer, ItemStack> overflow = player.getInventory().addItem(new ItemStack(material, stackSize));
                overflow.values().forEach(leftover ->
                        player.getWorld().dropItemNaturally(player.getLocation(), leftover));
                remaining -= stackSize;
            }
        }
        for (String commandTemplate : reward.commands()) {
            String command = commandTemplate.replace("{player}", player.getName());
            scheduler.runGlobal(() -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
        }
    }

    private int countEmptyStorageSlots(Player player) {
        int empty = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item == null || item.getType().isAir()) {
                empty++;
            }
        }
        return empty;
    }
}
