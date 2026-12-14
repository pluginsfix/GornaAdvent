package pluginsfix.gornaadvent.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

final class CalendarPolicyTest {

    private static final ZoneId MOSCOW = ZoneId.of("Europe/Moscow");

    @Test
    void personalStreakUnlocksOneDayPerCalendarDay() {
        CalendarPolicy policy = new CalendarPolicy(
                CalendarMode.PERSONAL_STREAK,
                30,
                LocalDate.of(2026, 12, 1),
                MOSCOW,
                false,
                Set.of(7, 14, 21, 28),
                30);
        UUID playerId = UUID.randomUUID();
        ZonedDateTime day1Noon = ZonedDateTime.of(2026, 12, 1, 12, 0, 0, 0, MOSCOW);

        PlayerProgress empty = PlayerProgress.empty(playerId);
        assertThat(policy.evaluateDay(empty, 1, day1Noon)).isEqualTo(DayState.AVAILABLE);
        assertThat(policy.evaluateDay(empty, 2, day1Noon)).isEqualTo(DayState.LOCKED);

        PlayerProgress afterDay1 = empty.withClaim(
                new ClaimRecord(playerId, 1, "coins-small", "Coins", day1Noon.toInstant()));
        assertThat(policy.evaluateDay(afterDay1, 1, day1Noon)).isEqualTo(DayState.CLAIMED);
        assertThat(policy.evaluateDay(afterDay1, 2, day1Noon)).isEqualTo(DayState.LOCKED);
        assertThat(policy.timeUntilUnlock(afterDay1, 2, day1Noon)).isEqualTo(Duration.ofHours(12));

        ZonedDateTime day2Morning = day1Noon.plusDays(1).withHour(8);
        assertThat(policy.evaluateDay(afterDay1, 2, day2Morning)).isEqualTo(DayState.AVAILABLE);
        assertThat(policy.findAvailableDay(afterDay1, day2Morning)).contains(2);
    }

    @Test
    void fixedSeasonRespectsMissedSettingAndPools() {
        CalendarPolicy strict = new CalendarPolicy(
                CalendarMode.FIXED_SEASON,
                30,
                LocalDate.of(2026, 12, 1),
                MOSCOW,
                false,
                Set.of(7, 14, 21, 28),
                30);
        PlayerProgress progress = PlayerProgress.empty(UUID.randomUUID());
        ZonedDateTime dec5 = ZonedDateTime.of(2026, 12, 5, 10, 0, 0, 0, MOSCOW);

        assertThat(strict.evaluateDay(progress, 3, dec5)).isEqualTo(DayState.MISSED);
        assertThat(strict.evaluateDay(progress, 5, dec5)).isEqualTo(DayState.AVAILABLE);
        assertThat(strict.evaluateDay(progress, 6, dec5)).isEqualTo(DayState.LOCKED);

        CalendarPolicy forgiving = new CalendarPolicy(
                CalendarMode.FIXED_SEASON,
                30,
                LocalDate.of(2026, 12, 1),
                MOSCOW,
                true,
                Set.of(7, 14, 21, 28),
                30);
        assertThat(forgiving.evaluateDay(progress, 3, dec5)).isEqualTo(DayState.AVAILABLE);

        assertThat(strict.poolForDay(1)).isEqualTo(RewardPoolType.NORMAL);
        assertThat(strict.poolForDay(14)).isEqualTo(RewardPoolType.MILESTONE);
        assertThat(strict.poolForDay(30)).isEqualTo(RewardPoolType.FINALE);
    }
}
