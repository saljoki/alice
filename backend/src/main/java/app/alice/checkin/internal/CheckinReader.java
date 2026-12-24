package app.alice.checkin.internal;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;

import app.alice.checkin.Checkins;
import org.springframework.stereotype.Component;

/** What other modules may read. */
@Component
class CheckinReader implements Checkins {

    private final CheckinRepository repository;

    CheckinReader(CheckinRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Checkin> latest(UUID userId, int count) {
        return repository.latest(userId, count);
    }

    @Override
    public Optional<Checkin> on(UUID userId, LocalDate date) {
        return repository.on(userId, date);
    }

    @Override
    public OptionalDouble averageStress(UUID userId, LocalDate from, LocalDate to) {
        return repository.averageStress(userId, from, to);
    }
}
