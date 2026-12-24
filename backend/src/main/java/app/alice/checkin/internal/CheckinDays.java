package app.alice.checkin.internal;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Decides which day a check-in may be saved for (D-60). A day starts and ends in the user's own time zone. */
record CheckinDays(CheckinFile limits) {

    /**
     * A check-in belongs to the day on which the user entered it. That makes it editable until local midnight, keeps
     * anyone from filling in an earlier day, and still accepts one that was entered offline and arrives late. A device
     * clock that runs ahead only matters around midnight.
     */
    boolean accepts(LocalDate date, Instant recordedAt, Instant now, ZoneId zone) {
        LocalDate earliest = LocalDate.ofInstant(now, zone).minusDays(limits.lateSyncDays());
        LocalDate latest = LocalDate.ofInstant(now.plus(Duration.ofMinutes(limits.clockToleranceMinutes())), zone);
        return !date.isBefore(earliest) && !date.isAfter(latest)
                && !recordedAt.isBefore(startOf(date, zone)) && recordedAt.isBefore(startOf(date.plusDays(1), zone));
    }

    private static Instant startOf(LocalDate date, ZoneId zone) {
        return date.atStartOfDay(zone).toInstant();
    }
}
