package pluginsfix.gornaadvent.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ClaimRecord(
        UUID playerId,
        int dayNumber,
        String rewardId,
        String rewardTitle,
        Instant claimedAt) {

    public ClaimRecord {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(rewardId, "rewardId");
        Objects.requireNonNull(rewardTitle, "rewardTitle");
        Objects.requireNonNull(claimedAt, "claimedAt");
        if (dayNumber < 1) {
            throw new IllegalArgumentException("dayNumber must be >= 1");
        }
    }
}
