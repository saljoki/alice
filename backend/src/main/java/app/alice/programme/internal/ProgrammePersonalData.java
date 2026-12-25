package app.alice.programme.internal;

import java.sql.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import app.alice.common.PersonalData;
import app.alice.common.Uuids;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class ProgrammePersonalData implements PersonalData {

    private final JdbcClient db;

    ProgrammePersonalData(JdbcClient db) {
        this.db = db;
    }

    @Override
    public Set<String> tables() {
        return Set.of("programme_enrolment", "programme_completion", "add_on_decline");
    }

    @Override
    public String section() {
        return "programmes";
    }

    @Override
    @Transactional(readOnly = true)
    public Object export(UUID userId) {
        return Map.of("programmes", rows(userId, """
                        SELECT programme_id AS programme, kind, status, left_plan AS changedToAnotherPlan, pace,
                            sessions_per_week AS sessionsPerWeek, started_on AS startedOn,
                            started_at AS startedAtUtc, ended_at AS endedAtUtc, release_id AS rulesVersion
                        FROM programme_enrolment WHERE user_id = ? ORDER BY started_at"""),
                "completedSessions", rows(userId, """
                        SELECT session_id AS session, title, activity_id AS chosenActivity, duration_seconds AS durationSeconds,
                            rating, area_rating AS lifeAreaRating, completed_on AS completedOn, completed_at AS completedAtUtc
                        FROM programme_completion WHERE user_id = ? ORDER BY completed_at"""),
                "declinedAddOns", rows(userId,
                        "SELECT declined_at AS declinedAtUtc FROM add_on_decline WHERE user_id = ?"));
    }

    @Override
    @Transactional
    public void delete(UUID userId) {
        for (String table : List.of("programme_completion", "programme_enrolment", "add_on_decline")) {
            db.sql("DELETE FROM " + table + " WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
        }
    }

    private List<Map<String, Object>> rows(UUID userId, String sql) {
        List<Map<String, Object>> rows = db.sql(sql).param(Uuids.toBytes(userId)).query().listOfRows();
        // Otherwise JSON would turn a day into midnight UTC.
        rows.forEach(row -> row.replaceAll((column, value) -> value instanceof Date day ? day.toLocalDate() : value));
        return rows;
    }
}
