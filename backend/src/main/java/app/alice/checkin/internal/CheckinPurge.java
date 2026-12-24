package app.alice.checkin.internal;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;

import app.alice.common.Purge;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Old daily check-ins become weekly averages. */
@Component
class CheckinPurge implements Purge {

    private final CheckinRepository repository;

    CheckinPurge(CheckinRepository repository) {
        this.repository = repository;
    }

    @Override
    public String table() {
        return "checkin";
    }

    @Override
    @Transactional
    public void purgeBefore(Instant limit) {
        LocalDate monday = LocalDate.ofInstant(limit, ZoneOffset.UTC).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        repository.condenseBefore(monday);
    }
}
