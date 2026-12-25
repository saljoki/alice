package app.alice.plan.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import app.alice.allocation.Allocation;
import app.alice.allocation.Allocation.FocusArea;
import app.alice.common.Uuids;
import app.alice.plan.Activity.Pillar;
import app.alice.plan.SessionsElsewhere.Place;
import app.alice.plan.internal.WeekGenerator.Choice;
import app.alice.plan.internal.WeekGenerator.Reason;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The SQL behind the Flexible Plan. */
@Repository
class PlanStore {

    enum SlotStatus {
        PLANNED, DONE, SKIPPED
    }

    record Week(UUID id, int number, LocalDate start, LocalDate end, List<FocusArea> focusAreas) {
    }

    record Slot(UUID id, UUID weekId, int position, String activityId, String versionId, Pillar pillar, SlotStatus status,
            @Nullable Integer rating) {
    }

    /** One slot of any week, as input for the next one. */
    record PastSlot(int weekNumber, String activityId, String plannedActivityId, Reason reason, @Nullable Integer rating) {
    }

    record DoneOn(String activityId, LocalDate date) {
    }

    record Session(UUID id, UUID slotId, String activityId, boolean stoppedEarly, int durationSeconds,
            @Nullable Integer minutesWalked, LocalDate doneOn, @Nullable Integer rating) {
    }

    private final JdbcClient jdbc;

    PlanStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Makes other changes to this user's plan wait until the transaction ends. */
    void lock(UUID userId, Instant now) {
        jdbc.sql("INSERT INTO flexible_plan (user_id, created_at) VALUES (?, ?) ON DUPLICATE KEY UPDATE user_id = user_id")
                .params(Uuids.toBytes(userId), utc(now)).update();
    }

    Optional<Week> latestWeek(UUID userId) {
        return jdbc.sql("""
                SELECT id, number, starts_on, ends_on, focus_areas FROM plan_week
                WHERE user_id = ? ORDER BY number DESC LIMIT 1""")
                .param(Uuids.toBytes(userId)).query(PlanStore::week).optional();
    }

    Week addWeek(UUID userId, int number, WeekDates dates, Allocation allocation, Instant now) {
        Week week = new Week(UUID.randomUUID(), number, dates.start(), dates.end(), allocation.focusAreas());
        jdbc.sql("""
                INSERT INTO plan_week (id, user_id, number, starts_on, ends_on, allocation_id, focus_areas, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(Uuids.toBytes(week.id), Uuids.toBytes(userId), number, dates.start(), dates.end(),
                        Uuids.toBytes(allocation.id()), join(allocation.focusAreas()), utc(now)).update();
        return week;
    }

    Week changeFocus(UUID userId, Week week, Allocation allocation) {
        jdbc.sql("UPDATE plan_week SET allocation_id = ?, focus_areas = ? WHERE user_id = ? AND id = ?")
                .params(Uuids.toBytes(allocation.id()), join(allocation.focusAreas()), Uuids.toBytes(userId), Uuids.toBytes(week.id))
                .update();
        return new Week(week.id, week.number, week.start, week.end, allocation.focusAreas());
    }

    List<Slot> slots(UUID userId, UUID weekId) {
        return jdbc.sql(SELECT_SLOT + " AND week_id = ? ORDER BY position")
                .params(Uuids.toBytes(userId), Uuids.toBytes(weekId)).query(PlanStore::slot).list();
    }

    Optional<Slot> slot(UUID userId, UUID slotId) {
        return jdbc.sql(SELECT_SLOT + " AND id = ?")
                .params(Uuids.toBytes(userId), Uuids.toBytes(slotId)).query(PlanStore::slot).optional();
    }

    void addSlot(UUID userId, UUID weekId, int position, Choice choice, String releaseId, Instant now) {
        jdbc.sql("""
                INSERT INTO plan_slot (id, user_id, week_id, position, activity_id, version_id, pillar, planned_activity_id,
                                       reason, score, release_id, status, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(Uuids.toBytes(UUID.randomUUID()), Uuids.toBytes(userId), Uuids.toBytes(weekId), position,
                        choice.activity().id(), choice.version().id(), choice.pillar().name(), choice.activity().id(),
                        choice.reason().name(), choice.score(), releaseId, SlotStatus.PLANNED.name(), utc(now)).update();
    }

    void removeSlotsNotDone(UUID userId, UUID weekId) {
        jdbc.sql("DELETE FROM plan_slot WHERE user_id = ? AND week_id = ? AND status <> 'DONE'")
                .params(Uuids.toBytes(userId), Uuids.toBytes(weekId)).update();
    }

    /** Also brings back a slot that was skipped. */
    void swap(UUID userId, UUID slotId, Choice choice, String releaseId) {
        jdbc.sql("""
                UPDATE plan_slot SET activity_id = ?, version_id = ?, reason = ?, score = ?, release_id = ?, status = 'PLANNED'
                WHERE user_id = ? AND id = ?""")
                .params(choice.activity().id(), choice.version().id(), choice.reason().name(), choice.score(), releaseId,
                        Uuids.toBytes(userId), Uuids.toBytes(slotId)).update();
    }

    void setStatus(UUID userId, UUID slotId, SlotStatus status) {
        jdbc.sql("UPDATE plan_slot SET status = ? WHERE user_id = ? AND id = ?")
                .params(status.name(), Uuids.toBytes(userId), Uuids.toBytes(slotId)).update();
    }

    void rate(UUID userId, UUID slotId, int rating) {
        jdbc.sql("UPDATE plan_slot SET rating = ? WHERE user_id = ? AND id = ?")
                .params(rating, Uuids.toBytes(userId), Uuids.toBytes(slotId)).update();
    }

    List<PastSlot> pastSlots(UUID userId) {
        return jdbc.sql("""
                SELECT w.number, s.activity_id, s.planned_activity_id, s.reason, s.rating
                FROM plan_slot s JOIN plan_week w ON w.id = s.week_id
                WHERE s.user_id = ? ORDER BY w.number, s.position""")
                .param(Uuids.toBytes(userId))
                .query((row, n) -> new PastSlot(row.getInt("number"), row.getString("activity_id"),
                        row.getString("planned_activity_id"), Reason.valueOf(row.getString("reason")), integer(row, "rating")))
                .list();
    }

    /** Each activity once per day on which it was done. */
    List<DoneOn> daysDone(UUID userId) {
        return jdbc.sql("""
                SELECT DISTINCT activity_id, done_on FROM activity_session
                WHERE user_id = ? AND NOT stopped_early ORDER BY done_on, activity_id""")
                .param(Uuids.toBytes(userId))
                .query((row, n) -> new DoneOn(row.getString("activity_id"), row.getObject("done_on", LocalDate.class))).list();
    }

    void addSession(UUID userId, Session session, Instant now) {
        jdbc.sql("""
                INSERT INTO activity_session (user_id, id, slot_id, activity_id, stopped_early, duration_seconds,
                                              minutes_walked, done_on, recorded_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(Arrays.asList(Uuids.toBytes(userId), Uuids.toBytes(session.id), Uuids.toBytes(session.slotId),
                        session.activityId, session.stoppedEarly, session.durationSeconds, session.minutesWalked,
                        session.doneOn, utc(now))).update();
    }

    Optional<Session> session(UUID userId, UUID sessionId) {
        return jdbc.sql(SELECT_SESSION + " AND a.id = ?")
                .params(Uuids.toBytes(userId), Uuids.toBytes(sessionId)).query(PlanStore::session).optional();
    }

    record PastSession(Place place, Session session) {
    }

    /** Finished activities, newest first. */
    List<PastSession> history(UUID userId, @Nullable Place before, int limit) {
        return jdbc.sql(SELECT_SESSION + " AND NOT a.stopped_early AND (? IS NULL OR (a.recorded_at, a.id) < (?, ?))"
                        + " ORDER BY a.recorded_at DESC, a.id DESC LIMIT ?")
                .params(Arrays.asList(Uuids.toBytes(userId), before == null ? null : utc(before.at()),
                        before == null ? null : utc(before.at()), before == null ? null : Uuids.toBytes(before.id()), limit))
                .query((row, n) -> new PastSession(place(row), session(row, n))).list();
    }

    Optional<Place> placeOf(UUID userId, UUID sessionId) {
        return jdbc.sql(SELECT_SESSION + " AND a.id = ?").params(Uuids.toBytes(userId), Uuids.toBytes(sessionId))
                .query((row, n) -> place(row)).optional();
    }

    int finishedCount(UUID userId) {
        return jdbc.sql("SELECT COUNT(*) FROM activity_session WHERE user_id = ? AND NOT stopped_early")
                .param(Uuids.toBytes(userId)).query(Integer.class).single();
    }

    static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static final String SELECT_SLOT = """
            SELECT id, week_id, position, activity_id, version_id, pillar, status, rating FROM plan_slot WHERE user_id = ?""";

    private static final String SELECT_SESSION = """
            SELECT a.id, a.slot_id, a.activity_id, a.stopped_early, a.duration_seconds, a.minutes_walked, a.done_on,
                a.recorded_at, s.rating
            FROM activity_session a LEFT JOIN plan_slot s ON s.id = a.slot_id AND s.user_id = a.user_id
            WHERE a.user_id = ?""";

    private static Week week(ResultSet row, int n) throws SQLException {
        return new Week(Uuids.read(row, "id"), row.getInt("number"), row.getObject("starts_on", LocalDate.class),
                row.getObject("ends_on", LocalDate.class),
                Arrays.stream(row.getString("focus_areas").split(",")).map(FocusArea::valueOf).toList());
    }

    private static Slot slot(ResultSet row, int n) throws SQLException {
        return new Slot(Uuids.read(row, "id"), Uuids.read(row, "week_id"), row.getInt("position"), row.getString("activity_id"),
                row.getString("version_id"), Pillar.valueOf(row.getString("pillar")), SlotStatus.valueOf(row.getString("status")),
                integer(row, "rating"));
    }

    private static Session session(ResultSet row, int n) throws SQLException {
        return new Session(Uuids.read(row, "id"), Uuids.read(row, "slot_id"), row.getString("activity_id"),
                row.getBoolean("stopped_early"), row.getInt("duration_seconds"), integer(row, "minutes_walked"),
                row.getObject("done_on", LocalDate.class), integer(row, "rating"));
    }

    private static Place place(ResultSet row) throws SQLException {
        return new Place(row.getObject("recorded_at", LocalDateTime.class).toInstant(ZoneOffset.UTC), Uuids.read(row, "id"));
    }

    private static @Nullable Integer integer(ResultSet row, String column) throws SQLException {
        int value = row.getInt(column);
        return row.wasNull() ? null : value;
    }

    private static String join(List<FocusArea> areas) {
        return areas.stream().map(FocusArea::name).collect(Collectors.joining(","));
    }
}
