package pluginsfix.gornaadvent.domain;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record PlayerProgress(UUID playerId, Map<Integer, ClaimRecord> claimsByDay) {

    public PlayerProgress {
        Objects.requireNonNull(playerId, "playerId");
        claimsByDay = claimsByDay == null ? Map.of() : Collections.unmodifiableMap(new HashMap<>(claimsByDay));
    }

    public static PlayerProgress empty(UUID playerId) {
        return new PlayerProgress(playerId, Map.of());
    }

    public boolean hasClaimed(int dayNumber) {
        return claimsByDay.containsKey(dayNumber);
    }

    public Optional<ClaimRecord> claimFor(int dayNumber) {
        return Optional.ofNullable(claimsByDay.get(dayNumber));
    }

    public int claimedCount() {
        return claimsByDay.size();
    }

    public int highestClaimedDay() {
        return claimsByDay.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
    }

    public Optional<LocalDate> lastClaimDate(ZoneId zoneId) {
        return claimsByDay.values().stream()
                .map(ClaimRecord::claimedAt)
                .max(Comparator.naturalOrder())
                .map(instant -> instant.atZone(zoneId).toLocalDate());
    }

    public PlayerProgress withClaim(ClaimRecord record) {
        Map<Integer, ClaimRecord> updated = new HashMap<>(claimsByDay);
        updated.put(record.dayNumber(), record);
        return new PlayerProgress(playerId, updated);
    }
}
