package app.alice.plan;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Sessions that users finish outside their weekly plan. They show and count together with the plan's activities. */
public interface SessionsElsewhere {

    /**
     * Newest first.
     *
     * @param before leaves out everything from this place on, or null to start with the newest
     */
    List<Finished> finished(UUID userId, @Nullable Place before, int limit);

    int finishedCount(UUID userId);

    /** Where one of these sessions stands in the history. */
    Optional<Place> placeOf(UUID userId, UUID id);

    /** @param minutes how long it took, at least 1 */
    record Finished(Place place, String name, List<Activity.Pillar> pillars, LocalDate on, int minutes, @Nullable Integer rating) {
    }

    record Place(Instant at, UUID id) {
    }
}
