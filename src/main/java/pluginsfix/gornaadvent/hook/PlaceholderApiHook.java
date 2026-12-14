package pluginsfix.gornaadvent.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import pluginsfix.gornaadvent.advent.AdventService;
import pluginsfix.gornaadvent.domain.CalendarPolicy;
import pluginsfix.gornaadvent.domain.PlayerProgress;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.Locale;
import java.util.Optional;

public final class PlaceholderApiHook extends PlaceholderExpansion {

    private final AdventService adventService;
    private final String version;

    public PlaceholderApiHook(AdventService adventService, String version) {
        this.adventService = adventService;
        this.version = version;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "gornaadvent";
    }

    @Override
    public @NotNull String getAuthor() {
        return "pluginsfix";
    }

    @Override
    public @NotNull String getVersion() {
        return version;
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        CalendarPolicy policy = adventService.config().policy();
        String key = params.toLowerCase(Locale.ROOT);
        if (key.equals("total_days")) {
            return Integer.toString(policy.totalDays());
        }
        if (player == null) {
            return "0";
        }
        PlayerProgress progress = adventService.cachedProgress(player.getUniqueId());
        ZonedDateTime now = ZonedDateTime.now(policy.zoneId());
        return switch (key) {
            case "claimed" -> Integer.toString(progress.claimedCount());
            case "available" -> policy.findAvailableDay(progress, now).isPresent() ? "1" : "0";
            case "current_day" -> Integer.toString(policy.findAvailableDay(progress, now)
                    .orElse(Math.min(policy.totalDays(), progress.highestClaimedDay())));
            case "next_time" -> {
                Optional<Duration> countdown = policy.nextUnlockCountdown(progress, now);
                yield countdown
                        .map(d -> d.isZero()
                                ? adventService.messages().readyNowLabel()
                                : adventService.messages().formatDuration(d))
                        .orElseGet(() -> adventService.messages().allCompletedLabel());
            }
            default -> null;
        };
    }
}
