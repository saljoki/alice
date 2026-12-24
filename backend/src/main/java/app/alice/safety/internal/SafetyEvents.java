package app.alice.safety.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import app.alice.common.Uuids;
import app.alice.safety.Trigger;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class SafetyEvents {

    /** The whole signposting screen. Only that is recorded: the card in between is a reminder of the same event. */
    static final String SCREEN = "screen";

    /**
     * @param sourceKey  what caused it. The same cause is only recorded once
     * @param openedFrom only for S4
     * @param inputs     the numbers the rule looked at as JSON, only for S2 and S3
     */
    record Event(Trigger trigger, String sourceKey, Instant occurredAt, Instant recordedAt, String releaseId, String shown,
            @Nullable String openedFrom, @Nullable String inputs) {
    }

    private final JdbcClient jdbc;

    SafetyEvents(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Does nothing if this cause is already on record. */
    void record(UUID userId, Event event) {
        jdbc.sql("""
                INSERT INTO safety_event (user_id, trigger_id, source_key, occurred_at, recorded_at, release_id, shown,
                                          opened_from, inputs)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE user_id = safety_event.user_id
                """)
                .params(Uuids.toBytes(userId), code(event.trigger()), event.sourceKey(), utc(event.occurredAt()),
                        utc(event.recordedAt()), event.releaseId(), event.shown(), event.openedFrom(), event.inputs())
                .update();
    }

    Optional<Event> latest(UUID userId, Trigger trigger) {
        return jdbc.sql("""
                SELECT * FROM safety_event WHERE user_id = ? AND trigger_id = ? ORDER BY occurred_at DESC LIMIT 1
                """)
                .params(Uuids.toBytes(userId), code(trigger)).query(SafetyEvents::read).optional();
    }

    List<Event> all(UUID userId) {
        return jdbc.sql("SELECT * FROM safety_event WHERE user_id = ? ORDER BY occurred_at, trigger_id, source_key")
                .param(Uuids.toBytes(userId)).query(SafetyEvents::read).list();
    }

    void deleteAll(UUID userId) {
        jdbc.sql("DELETE FROM safety_event WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
    }

    private static Event read(ResultSet row, int number) throws SQLException {
        return new Event(Trigger.valueOf(row.getString("trigger_id").toUpperCase(Locale.ROOT)), row.getString("source_key"),
                instant(row, "occurred_at"), instant(row, "recorded_at"), row.getString("release_id"),
                row.getString("shown"), row.getString("opened_from"), row.getString("inputs"));
    }

    private static String code(Trigger trigger) {
        return trigger.name().toLowerCase(Locale.ROOT);
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        return row.getObject(column, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
