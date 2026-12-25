package app.alice.analytics.internal;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import app.alice.common.Uuids;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class AnalyticsEvents {

    private static final TypeReference<Map<String, Object>> PROPERTIES = new TypeReference<>() {
    };

    private final JdbcClient jdbc;
    private final JsonMapper json;

    AnalyticsEvents(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** Does nothing if this event was stored before. */
    void store(UUID userId, UUID id, EventList.Checked event, Instant occurredAt, Instant receivedAt) {
        jdbc.sql("""
                INSERT INTO analytics_event (user_id, id, name, occurred_at, received_at, reveals_health, properties)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE id = analytics_event.id
                """)
                .params(Uuids.toBytes(userId), Uuids.toBytes(id), event.name(), utc(occurredAt), utc(receivedAt),
                        event.revealsHealth(), json.writeValueAsString(event.properties()))
                .update();
    }

    List<Stored> all(UUID userId) {
        return jdbc.sql("SELECT name, occurred_at, received_at, properties FROM analytics_event WHERE user_id = ? ORDER BY occurred_at, id")
                .param(Uuids.toBytes(userId))
                .query((row, number) -> new Stored(row.getString("name"),
                        row.getObject("occurred_at", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        row.getObject("received_at", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        json.readValue(row.getString("properties"), PROPERTIES)))
                .list();
    }

    /** Replaces the events of complete days with counts, leaving out counts with too few people behind them. */
    void condenseBefore(LocalDate day, int minimumGroupSize) {
        jdbc.sql("""
                INSERT INTO analytics_day (day, name, events)
                SELECT DATE(occurred_at) AS event_day, name, COUNT(*) FROM analytics_event
                WHERE occurred_at < ? GROUP BY event_day, name HAVING COUNT(DISTINCT user_id) >= ?
                """)
                .params(day, minimumGroupSize).update();
        jdbc.sql("DELETE FROM analytics_event WHERE occurred_at < ?").param(day).update();
    }

    void deleteAll(UUID userId) {
        jdbc.sql("DELETE FROM analytics_event WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    record Stored(String name, Instant occurredAt, Instant receivedAt, Map<String, Object> properties) {
    }
}
