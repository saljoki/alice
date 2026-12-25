package app.alice.plan.internal;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import app.alice.allocation.Allocation;
import app.alice.allocation.Allocation.Breathing;
import app.alice.allocation.Allocations;
import app.alice.analytics.Analytics;
import app.alice.common.ApiException;
import app.alice.common.Columns;
import app.alice.common.Uuids;
import app.alice.plan.Activity;
import app.alice.plan.Activity.Phase;
import app.alice.plan.Activity.Version;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** SOS: which breathing exercise to suggest (D-50), and a record of each use. */
@Service
class SosService {

    record SosView(String suggested, List<Exercise> exercises) {
    }

    record Exercise(String id, String name, String description, List<Phase> rhythm, int minutes) {
    }

    record Use(UUID id, String exerciseId, int durationSeconds, @Nullable Integer before, @Nullable Integer after, Instant usedAt,
            String entryScreen) {
    }

    private final PlanConfig config;
    private final Catalogue catalogue;
    private final Allocations allocations;
    private final Analytics analytics;
    private final JdbcClient jdbc;
    private final Clock clock;

    SosService(PlanConfig config, Catalogue catalogue, Allocations allocations, Analytics analytics, JdbcClient jdbc, Clock clock) {
        this.config = config;
        this.catalogue = catalogue;
        this.allocations = allocations;
        this.analytics = analytics;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    SosView exercises(UUID userId) {
        Breathing breathing = allocations.current(userId).map(Allocation::breathing).orElse(Breathing.CYCLIC_SIGHING);
        List<Exercise> exercises = config.sos().values().stream().sorted().map(id -> {
            Activity activity = catalogue.get(id);
            Version version = activity.versions().getFirst();
            return new Exercise(id, activity.name(), activity.description(), version.rhythm(), version.minutes());
        }).toList();
        return new SosView(config.sos().get(breathing), exercises);
    }

    /** Safe to repeat: the client may have been offline and sends a use until it gets an answer. */
    @Transactional
    void log(UUID userId, Use use) {
        if (!config.sos().containsValue(use.exerciseId)) {
            throw ApiException.invalid("invalid_exercise", "Not an SOS exercise");
        }
        // The use counts even if the device's clock is wrong, so a time that can't be right counts as now.
        Instant now = clock.instant();
        Instant usedAt = use.usedAt.isAfter(now) || use.usedAt.isBefore(Instant.EPOCH) ? now : use.usedAt;
        try {
            jdbc.sql("""
                    INSERT INTO sos_use (user_id, id, exercise_id, duration_seconds, stress_before, stress_after, entry_screen, used_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)""")
                    .params(Arrays.asList(Uuids.toBytes(userId), Uuids.toBytes(use.id), use.exerciseId, use.durationSeconds, use.before,
                            use.after, use.entryScreen, Columns.utc(usedAt))).update();
        } catch (DuplicateKeyException alreadyLogged) {
            return;
        }
        Map<String, Object> properties = new HashMap<>(Map.of("exercise_id", use.exerciseId));
        if (use.before != null) {
            properties.put("before", use.before);
        }
        if (use.after != null) {
            properties.put("after", use.after);
        }
        analytics.track(userId, "sos_completed", properties);
    }
}
