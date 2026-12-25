package app.alice.checkin.internal;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;

import app.alice.checkin.Checkins.Checkin;
import app.alice.common.Uuids;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class CheckinRepository {

    private final JdbcClient jdbc;

    CheckinRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Makes everything else that saves a check-in for this user wait until the transaction ends. Must come first in
     * the transaction: MySQL fixes what later reads can see at the first ordinary read.
     *
     * @return false if there is no such account
     */
    boolean lockUser(UUID userId) {
        return jdbc.sql("SELECT 1 FROM account WHERE user_id = ? FOR UPDATE")
                .param(Uuids.toBytes(userId)).query(Integer.class).optional().isPresent();
    }

    /** Keeps the entry the user made last, whatever order they arrive in. */
    void save(UUID userId, Checkin checkin, Instant recordedAt, Instant savedAt) {
        // MySQL applies these assignments in order, so recorded_at must come last: the others compare with it.
        jdbc.sql("""
                INSERT INTO checkin (user_id, checkin_date, stress, mood, recorded_at, saved_at)
                VALUES (?, ?, ?, ?, ?, ?) AS new
                ON DUPLICATE KEY UPDATE
                    stress = IF(new.recorded_at > checkin.recorded_at, new.stress, checkin.stress),
                    mood = IF(new.recorded_at > checkin.recorded_at, new.mood, checkin.mood),
                    saved_at = IF(new.recorded_at > checkin.recorded_at, new.saved_at, checkin.saved_at),
                    recorded_at = GREATEST(new.recorded_at, checkin.recorded_at)
                """)
                .params(Uuids.toBytes(userId), checkin.date(), checkin.stress(), checkin.mood(), utc(recordedAt), utc(savedAt))
                .update();
    }

    Optional<Checkin> on(UUID userId, LocalDate date) {
        return jdbc.sql("SELECT checkin_date, stress, mood FROM checkin WHERE user_id = ? AND checkin_date = ?")
                .params(Uuids.toBytes(userId), date).query(CheckinRepository::read).optional();
    }

    List<Checkin> latest(UUID userId, int count) {
        return jdbc.sql("""
                SELECT checkin_date, stress, mood FROM checkin WHERE user_id = ? ORDER BY checkin_date DESC LIMIT ?
                """)
                .params(Uuids.toBytes(userId), count).query(CheckinRepository::read).list();
    }

    /** Both dates included. */
    List<Checkin> between(UUID userId, LocalDate from, LocalDate to) {
        return jdbc.sql("""
                SELECT checkin_date, stress, mood FROM checkin
                WHERE user_id = ? AND checkin_date BETWEEN ? AND ? ORDER BY checkin_date
                """)
                .params(Uuids.toBytes(userId), from, to).query(CheckinRepository::read).list();
    }

    /** Both dates included. */
    OptionalDouble averageStress(UUID userId, LocalDate from, LocalDate to) {
        return between(userId, from, to).stream().mapToInt(Checkin::stress).average();
    }

    List<Stored> all(UUID userId) {
        return jdbc.sql("""
                SELECT checkin_date, stress, mood, recorded_at, saved_at FROM checkin WHERE user_id = ? ORDER BY checkin_date
                """)
                .param(Uuids.toBytes(userId))
                .query((row, number) -> new Stored(row.getObject("checkin_date", LocalDate.class), row.getInt("stress"),
                        row.getInt("mood"), row.getObject("recorded_at", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        row.getObject("saved_at", LocalDateTime.class).toInstant(ZoneOffset.UTC)))
                .list();
    }

    List<Week> weeks(UUID userId) {
        return jdbc.sql("""
                SELECT week_start, checkins, average_stress, average_mood FROM checkin_week WHERE user_id = ? ORDER BY week_start
                """)
                .param(Uuids.toBytes(userId))
                .query((row, number) -> new Week(row.getObject("week_start", LocalDate.class), row.getInt("checkins"),
                        row.getBigDecimal("average_stress"), row.getBigDecimal("average_mood")))
                .list();
    }

    /** Replaces everyone's check-ins before this Monday with weekly averages. Only complete weeks, so each is done once. */
    void condenseBefore(LocalDate monday) {
        jdbc.sql("""
                INSERT INTO checkin_week (user_id, week_start, checkins, average_stress, average_mood)
                SELECT user_id, checkin_date - INTERVAL WEEKDAY(checkin_date) DAY AS monday, COUNT(*), AVG(stress), AVG(mood)
                FROM checkin WHERE checkin_date < ? GROUP BY user_id, monday
                """)
                .param(monday).update();
        jdbc.sql("DELETE FROM checkin WHERE checkin_date < ?").param(monday).update();
    }

    void deleteAll(UUID userId) {
        jdbc.sql("DELETE FROM checkin WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
        jdbc.sql("DELETE FROM checkin_week WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
    }

    private static Checkin read(ResultSet row, int number) throws SQLException {
        return new Checkin(row.getObject("checkin_date", LocalDate.class), row.getInt("stress"), row.getInt("mood"));
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    record Stored(LocalDate date, int stress, int mood, Instant recordedAt, Instant savedAt) {
    }

    record Week(LocalDate weekStart, int checkins, BigDecimal averageStress, BigDecimal averageMood) {
    }
}
