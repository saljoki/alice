package app.alice.checkin.internal;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class CheckinDaysTest {

    private static final ZoneId LONDON = ZoneId.of("Europe/London");
    private static final ZoneId AUCKLAND = ZoneId.of("Pacific/Auckland");

    private final CheckinDays days = new CheckinDays(new CheckinFile("draft", 14, 5));

    @ParameterizedTest
    @CsvSource({
            "2026-01-20, 2026-01-20T08:00:00Z, true,  entered today",
            "2026-01-20, 2026-01-20T00:00:00Z, true,  first moment of the day",
            "2026-01-20, 2026-01-19T23:59:59Z, false, a moment before the day began",
            "2026-01-19, 2026-01-20T00:00:00Z, false, a moment after the day ended",
            "2026-01-19, 2026-01-20T08:00:00Z, false, filling in yesterday",
            "2026-01-21, 2026-01-20T08:00:00Z, false, filling in tomorrow",
            "2026-01-19, 2026-01-19T23:59:59Z, true,  entered yesterday and synced today",
            "2026-01-06, 2026-01-06T12:00:00Z, true,  synced 14 days later",
            "2026-01-05, 2026-01-05T23:59:59Z, false, synced 15 days later",
            "2026-01-20, 2026-01-20T11:00:00Z, true,  a clock that is hours ahead but on the same day",
            "2026-01-20, +1000000000-12-31T23:59:59Z, false, later than any date",
            "2026-01-20, -1000000000-01-01T00:00:00Z, false, earlier than any date",
    })
    void acceptsTheDayOnWhichItWasEntered(LocalDate date, Instant recordedAt, boolean accepted, String why) {
        assertThat(days.accepts(date, recordedAt, Instant.parse("2026-01-20T09:00:00Z"), LONDON)).as(why).isEqualTo(accepted);
    }

    @ParameterizedTest
    @CsvSource({"2026-01-20T23:55:00Z, true", "2026-01-20T23:54:59Z, false"})
    void aFastClockMayReachTheNextDayAFewMinutesEarly(Instant now, boolean accepted) {
        assertThat(days.accepts(LocalDate.of(2026, 1, 21), Instant.parse("2026-01-21T00:01:00Z"), now, LONDON)).isEqualTo(accepted);
    }

    @Test
    void aDayIsTheUsersOwnDay() {
        Instant now = Instant.parse("2026-01-20T22:00:00Z");

        assertThat(days.accepts(LocalDate.of(2026, 1, 21), now, now, AUCKLAND)).isTrue();
        assertThat(days.accepts(LocalDate.of(2026, 1, 20), now, now, AUCKLAND)).isFalse();
    }

    @Test
    void midnightFollowsSummerTime() {
        // The clocks went forward in London on 29 March 2026, so 30 March began at 23:00 UTC.
        Instant now = Instant.parse("2026-03-29T23:00:00Z");

        assertThat(days.accepts(LocalDate.of(2026, 3, 30), now, now, LONDON)).isTrue();
        assertThat(days.accepts(LocalDate.of(2026, 3, 29), now, now, LONDON)).isFalse();
        assertThat(days.accepts(LocalDate.of(2026, 3, 29), now.minusSeconds(1), now, LONDON)).isTrue();
    }
}
