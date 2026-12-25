package app.alice.programme.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import app.alice.allocation.Allocation.Pace;
import app.alice.assessment.Assessments.DatedScore;
import app.alice.common.Uuids;
import app.alice.plan.SessionsElsewhere.Place;
import app.alice.programme.internal.Programme.Kind;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import static app.alice.common.Columns.code;
import static app.alice.common.Columns.fromCode;
import static app.alice.common.Columns.instant;
import static app.alice.common.Columns.utc;

@Repository
class EnrolmentStore {

    /** The one in progress if there is one, otherwise the last one. */
    private static final String LATEST = """
            SELECT * FROM programme_enrolment WHERE user_id = ? AND kind = ?
            ORDER BY ended_at IS NULL DESC, started_at DESC LIMIT 1""";

    private final JdbcClient db;

    EnrolmentStore(JdbcClient db) {
        this.db = db;
    }

    Optional<Enrolment> latest(UUID userId, Kind kind) {
        return db.sql(LATEST).params(Uuids.toBytes(userId), code(kind)).query(EnrolmentStore::enrolment).optional();
    }

    /**
     * Waits for other changes to the same programme. Must come before every other read in the transaction, because MySQL
     * keeps showing a transaction the data as it was at its first ordinary read.
     */
    Optional<Enrolment> lockLatest(UUID userId, Kind kind) {
        return db.sql(LATEST + " FOR UPDATE").params(Uuids.toBytes(userId), code(kind)).query(EnrolmentStore::enrolment)
                .optional();
    }

    /** Newest first. */
    List<Enrolment> finishedAddOns(UUID userId) {
        return db.sql("""
                SELECT * FROM programme_enrolment WHERE user_id = ? AND kind = 'add_on' AND status = 'finished'
                ORDER BY started_at DESC""").params(Uuids.toBytes(userId)).query(EnrolmentStore::enrolment).list();
    }

    /** Does nothing if the user already has one of this kind in progress. */
    void start(Enrolment enrolment) {
        db.sql("""
                INSERT INTO programme_enrolment (id, user_id, kind, programme_id, status, pace, sessions_per_week,
                    allocated_sessions, started_on, started_at, release_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE id = id""")
                .params(Uuids.toBytes(enrolment.id()), Uuids.toBytes(enrolment.userId()), code(enrolment.kind()),
                        enrolment.programmeId(), code(enrolment.status()), code(enrolment.pace()),
                        enrolment.sessionsPerWeek(), enrolment.allocatedSessions(), enrolment.startedOn(),
                        utc(enrolment.startedAt()), enrolment.releaseId())
                .update();
    }

    void update(Enrolment enrolment) {
        db.sql("""
                UPDATE programme_enrolment SET status = ?, left_plan = ?, pace = ?, sessions_per_week = ?,
                    allocated_sessions = ?, ended_at = ?
                WHERE user_id = ? AND id = ?""")
                .params(code(enrolment.status()), enrolment.leftPlan(), code(enrolment.pace()), enrolment.sessionsPerWeek(),
                        enrolment.allocatedSessions(), enrolment.endedAt() == null ? null : utc(enrolment.endedAt()),
                        Uuids.toBytes(enrolment.userId()), Uuids.toBytes(enrolment.id()))
                .update();
    }

    boolean hasCompletion(UUID userId, UUID completionId) {
        return db.sql("SELECT COUNT(*) FROM programme_completion WHERE user_id = ? AND completion_id = ?")
                .params(Uuids.toBytes(userId), Uuids.toBytes(completionId)).query(Integer.class).single() > 0;
    }

    void complete(Enrolment enrolment, UUID completionId, String sessionId, String title, @Nullable String activityId,
            int durationSeconds, @Nullable Integer rating, @Nullable Integer areaRating, LocalDate day, Instant at) {
        db.sql("""
                INSERT INTO programme_completion (user_id, completion_id, enrolment_id, session_id, title, activity_id,
                    duration_seconds, rating, area_rating, completed_on, completed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE completion_id = completion_id""")
                .params(Uuids.toBytes(enrolment.userId()), Uuids.toBytes(completionId), Uuids.toBytes(enrolment.id()),
                        sessionId, title, activityId, durationSeconds, rating, areaRating, day, utc(at))
                .update();
    }

    record Completed(UUID id, String sessionId, String title, @Nullable String activityId, int durationSeconds,
            @Nullable Integer rating, LocalDate on, Instant at) {
    }

    /** Newest first. With {@code before}, only what comes before that moment and ID. */
    List<Completed> completed(UUID userId, @Nullable Place before, int limit) {
        LocalDateTime at = before == null ? null : utc(before.at());
        return db.sql("""
                SELECT * FROM programme_completion
                WHERE user_id = ? AND (? IS NULL OR (completed_at, completion_id) < (?, ?))
                ORDER BY completed_at DESC, completion_id DESC LIMIT ?""")
                .params(Arrays.asList(Uuids.toBytes(userId), at, at, before == null ? null : Uuids.toBytes(before.id()), limit))
                .query((row, number) -> new Completed(Uuids.read(row, "completion_id"), row.getString("session_id"),
                        row.getString("title"), row.getString("activity_id"), row.getInt("duration_seconds"),
                        row.getObject("rating", Integer.class), row.getObject("completed_on", LocalDate.class),
                        instant(row, "completed_at"))).list();
    }

    int completedCount(UUID userId) {
        return db.sql("SELECT COUNT(*) FROM programme_completion WHERE user_id = ?").param(Uuids.toBytes(userId))
                .query(Integer.class).single();
    }

    Optional<Instant> completedAt(UUID userId, UUID completionId) {
        return db.sql("SELECT completed_at FROM programme_completion WHERE user_id = ? AND completion_id = ?")
                .params(Uuids.toBytes(userId), Uuids.toBytes(completionId))
                .query((row, number) -> instant(row, "completed_at")).optional();
    }

    /** The day on which each session was first done. */
    Map<String, LocalDate> doneOn(Enrolment enrolment) {
        Map<String, LocalDate> days = new HashMap<>();
        db.sql("""
                SELECT session_id, MIN(completed_on) AS first_done FROM programme_completion
                WHERE user_id = ? AND enrolment_id = ? GROUP BY session_id""")
                .params(Uuids.toBytes(enrolment.userId()), Uuids.toBytes(enrolment.id()))
                .query(row -> {
                    days.put(row.getString("session_id"), row.getObject("first_done", LocalDate.class));
                });
        return days;
    }

    /** The last rating the user gave a life area inside its add-on. */
    Optional<DatedScore> areaRating(UUID userId, String programmeId) {
        return db.sql("""
                SELECT completion.area_rating, completion.completed_at
                FROM programme_completion completion
                    JOIN programme_enrolment enrolment ON enrolment.id = completion.enrolment_id
                WHERE completion.user_id = ? AND enrolment.user_id = ? AND enrolment.programme_id = ?
                    AND completion.area_rating IS NOT NULL
                ORDER BY completion.completed_at DESC LIMIT 1""")
                .params(Uuids.toBytes(userId), Uuids.toBytes(userId), programmeId)
                .query((row, number) -> new DatedScore(row.getInt("area_rating"), instant(row, "completed_at"))).optional();
    }

    void decline(UUID userId, Instant at) {
        db.sql("INSERT INTO add_on_decline (user_id, declined_at) VALUES (?, ?) ON DUPLICATE KEY UPDATE declined_at = ?")
                .params(Uuids.toBytes(userId), utc(at), utc(at)).update();
    }

    Optional<Instant> declinedAt(UUID userId) {
        return db.sql("SELECT declined_at FROM add_on_decline WHERE user_id = ?").params(Uuids.toBytes(userId))
                .query((row, number) -> instant(row, "declined_at")).optional();
    }

    private static Enrolment enrolment(ResultSet row, int number) throws SQLException {
        return new Enrolment(Uuids.read(row, "id"), Uuids.read(row, "user_id"), fromCode(Kind.class, row.getString("kind")),
                row.getString("programme_id"), fromCode(Enrolment.Status.class, row.getString("status")),
                row.getBoolean("left_plan"), fromCode(Pace.class, row.getString("pace")), row.getInt("sessions_per_week"),
                row.getInt("allocated_sessions"), row.getObject("started_on", LocalDate.class), instant(row, "started_at"),
                instant(row, "ended_at"), row.getString("release_id"));
    }
}
