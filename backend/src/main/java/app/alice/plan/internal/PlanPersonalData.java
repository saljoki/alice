package app.alice.plan.internal;

import java.sql.Date;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import app.alice.common.PersonalData;
import app.alice.common.Uuids;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class PlanPersonalData implements PersonalData {

    record Export(@Nullable Instant weeklyPlanSince, List<Map<String, Object>> weeklyPlan, List<Map<String, Object>> activitiesDone, List<Map<String, Object>> sosExercises) {
    }

    private final JdbcClient jdbc;
    private final Catalogue catalogue;

    PlanPersonalData(JdbcClient jdbc, Catalogue catalogue) {
        this.jdbc = jdbc;
        this.catalogue = catalogue;
    }

    @Override
    public Set<String> tables() {
        return Set.of("flexible_plan", "plan_week", "plan_slot", "activity_session", "sos_use");
    }

    @Override
    public String section() {
        return "activities";
    }

    @Override
    public Export export(UUID userId) {
        Instant since = jdbc.sql("SELECT created_at FROM flexible_plan WHERE user_id = ?").param(Uuids.toBytes(userId))
                .query((row, n) -> row.getObject("created_at", LocalDateTime.class).toInstant(ZoneOffset.UTC))
                .optional().orElse(null);
        return new Export(since,
                rows(userId, """
                        SELECT s.activity_id AS activity, s.version_id AS version, s.planned_activity_id AS firstPlanned,
                               s.position AS position, w.number AS week, w.starts_on AS weekStart,
                               w.ends_on AS weekEnd, w.focus_areas AS focusAreas, LOWER(s.pillar) AS pillar,
                               LOWER(s.status) AS status, s.rating AS rating, LOWER(s.reason) AS whyChosen,
                               s.score AS scoreWhenChosen, s.created_at AS plannedAtUtc, s.release_id AS rulesVersion
                        FROM plan_slot s JOIN plan_week w ON w.id = s.week_id
                        WHERE s.user_id = ? ORDER BY w.number, s.position"""),
                rows(userId, """
                        SELECT activity_id AS activity, done_on AS date, duration_seconds AS durationSeconds,
                               minutes_walked AS minutesWalked, stopped_early AS stoppedEarly, recorded_at AS recordedAtUtc
                        FROM activity_session WHERE user_id = ? ORDER BY recorded_at, id"""),
                rows(userId, """
                        SELECT exercise_id AS activity, used_at AS usedAtUtc, duration_seconds AS durationSeconds,
                               stress_before AS ratingBefore, stress_after AS ratingAfter, entry_screen AS openedFrom
                        FROM sos_use WHERE user_id = ? ORDER BY used_at, id"""));
    }

    @Override
    @Transactional
    public void delete(UUID userId) {
        for (String table : List.of("plan_slot", "plan_week", "activity_session", "sos_use", "flexible_plan")) {
            jdbc.sql("DELETE FROM " + table + " WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
        }
    }

    private List<Map<String, Object>> rows(UUID userId, String sql) {
        List<Map<String, Object>> rows = jdbc.sql(sql).param(Uuids.toBytes(userId)).query().listOfRows();
        rows.forEach(row -> row.replaceAll((column, value) -> switch (value) {
            case String id when column.equals("activity") || column.equals("firstPlanned") -> catalogue.get(id).name();
            // Otherwise JSON would turn a day into midnight UTC.
            case Date day -> day.toLocalDate();
            case null, default -> value;
        }));
        return rows;
    }
}
