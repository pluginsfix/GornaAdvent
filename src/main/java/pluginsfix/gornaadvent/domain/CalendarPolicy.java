package pluginsfix.gornaadvent.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public record CalendarPolicy(
        CalendarMode mode,
        int totalDays,
        LocalDate seasonStartDate,
        ZoneId zoneId,
        boolean allowMissedClaim,
        Set<Integer> milestoneDays,
        int finaleDay) {

    public CalendarPolicy {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(seasonStartDate, "seasonStartDate");
        Objects.requireNonNull(zoneId, "zoneId");
        if (totalDays < 1 || totalDays > 30) {
            throw new IllegalArgumentException("totalDays must be in 1..30");
        }
        milestoneDays = milestoneDays == null ? Set.of() : Set.copyOf(milestoneDays);
    }

    public RewardPoolType poolForDay(int dayNumber) {
        if (dayNumber == finaleDay) {
            return RewardPoolType.FINALE;
        }
        if (milestoneDays.contains(dayNumber)) {
            return RewardPoolType.MILESTONE;
        }
        return RewardPoolType.NORMAL;
    }

    public DayState evaluateDay(PlayerProgress progress, int dayNumber, ZonedDateTime now) {
        if (progress.hasClaimed(dayNumber)) {
            return DayState.CLAIMED;
        }
        LocalDate today = now.withZoneSameInstant(zoneId).toLocalDate();
        if (mode == CalendarMode.PERSONAL_STREAK) {
            int nextDay = progress.highestClaimedDay() + 1;
            if (dayNumber != nextDay) {
                return DayState.LOCKED;
            }
            Optional<LocalDate> lastClaim = progress.lastClaimDate(zoneId);
            if (lastClaim.isPresent() && !today.isAfter(lastClaim.get())) {
                return DayState.LOCKED;
            }
            return DayState.AVAILABLE;
        }
        long elapsedDays = ChronoUnit.DAYS.between(seasonStartDate, today);
        int currentSeasonDay = (int) elapsedDays + 1;
        if (dayNumber == currentSeasonDay) {
            return DayState.AVAILABLE;
        }
        if (dayNumber < currentSeasonDay) {
            return allowMissedClaim ? DayState.AVAILABLE : DayState.MISSED;
        }
        return DayState.LOCKED;
    }

    public Duration timeUntilUnlock(PlayerProgress progress, int dayNumber, ZonedDateTime now) {
        ZonedDateTime zonedNow = now.withZoneSameInstant(zoneId);
        LocalDate today = zonedNow.toLocalDate();
        if (mode == CalendarMode.PERSONAL_STREAK) {
            int nextDay = progress.highestClaimedDay() + 1;
            Optional<LocalDate> lastClaim = progress.lastClaimDate(zoneId);
            boolean claimedToday = lastClaim.isPresent() && !today.isAfter(lastClaim.get());
            int daysToWait = Math.max(0, dayNumber - nextDay) + (claimedToday ? 1 : 0);
            if (daysToWait == 0) {
                return Duration.ZERO;
            }
            ZonedDateTime unlockTime = today.plusDays(daysToWait).atStartOfDay(zoneId);
            Duration between = Duration.between(zonedNow, unlockTime);
            return between.isNegative() ? Duration.ZERO : between;
        }
        LocalDate unlockDate = seasonStartDate.plusDays(dayNumber - 1L);
        ZonedDateTime unlockTime = unlockDate.atStartOfDay(zoneId);
        Duration between = Duration.between(zonedNow, unlockTime);
        return between.isNegative() ? Duration.ZERO : between;
    }

    public Optional<Integer> findAvailableDay(PlayerProgress progress, ZonedDateTime now) {
        for (int day = 1; day <= totalDays; day++) {
            if (evaluateDay(progress, day, now) == DayState.AVAILABLE) {
                return Optional.of(day);
            }
        }
        return Optional.empty();
    }

    public Optional<Duration> nextUnlockCountdown(PlayerProgress progress, ZonedDateTime now) {
        if (findAvailableDay(progress, now).isPresent()) {
            return Optional.of(Duration.ZERO);
        }
        for (int day = 1; day <= totalDays; day++) {
            if (evaluateDay(progress, day, now) == DayState.LOCKED) {
                return Optional.of(timeUntilUnlock(progress, day, now));
            }
        }
        return Optional.empty();
    }
}
