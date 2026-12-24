package app.alice.checkin;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;

public interface Checkins {

    /** Newest first. Missed days are simply absent. */
    List<Checkin> latest(UUID userId, int count);

    Optional<Checkin> on(UUID userId, LocalDate date);

    /** Average stress over both dates and the days between them. Empty if there were no check-ins. */
    OptionalDouble averageStress(UUID userId, LocalDate from, LocalDate to);

    record Checkin(LocalDate date, int stress, int mood) {
    }
}
