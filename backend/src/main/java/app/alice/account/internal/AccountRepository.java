package app.alice.account.internal;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import app.alice.account.Accounts.Account;
import app.alice.account.Profile;
import app.alice.account.Profile.Sex;
import app.alice.common.Uuids;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class AccountRepository {

    record Row(Account account, @Nullable Instant deletionRequestedAt) {
    }

    private final JdbcClient db;

    AccountRepository(JdbcClient db) {
        this.db = db;
    }

    /** Keeps the first version and returns false if the account already exists, because a sign-up can be sent again. */
    boolean create(UUID userId, Instant now, int birthYear, ZoneId timeZone) {
        try {
            db.sql("INSERT INTO account (user_id, created_at, birth_year, time_zone) VALUES (?, ?, ?, ?)")
                    .params(Uuids.toBytes(userId), Timestamp.from(now), birthYear, timeZone.getId()).update();
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    Optional<Row> find(UUID userId) {
        return db.sql("SELECT * FROM account WHERE user_id = ?").param(Uuids.toBytes(userId))
                .query(AccountRepository::read).optional();
    }

    Optional<Instant> deletionRequestedAt(UUID userId) {
        return db.sql("SELECT deletion_requested_at FROM account WHERE user_id = ? AND deletion_requested_at IS NOT NULL")
                .param(Uuids.toBytes(userId))
                .query((row, n) -> row.getTimestamp("deletion_requested_at").toInstant()).optional();
    }

    /** Makes other changes to this user's profile wait until this transaction ends. */
    void lock(UUID userId) {
        db.sql("SELECT user_id FROM account WHERE user_id = ? FOR UPDATE").param(Uuids.toBytes(userId))
                .query((row, n) -> Uuids.read(row, "user_id")).optional();
    }

    void updateTimeZone(UUID userId, ZoneId timeZone) {
        db.sql("UPDATE account SET time_zone = ? WHERE user_id = ?").params(timeZone.getId(), Uuids.toBytes(userId)).update();
    }

    /** Facts that are null keep their value. */
    void updateProfile(UUID userId, @Nullable Sex sex, int daysPerWeek, int minutesPerDay,
            @Nullable Boolean willingToFollowPlan, @Nullable BigDecimal bmi) {
        db.sql("""
                        UPDATE account SET days_per_week = :days, minutes_per_day = :minutes, sex = COALESCE(:sex, sex),
                            willing_to_follow_plan = COALESCE(:willing, willing_to_follow_plan), bmi = COALESCE(:bmi, bmi)
                        WHERE user_id = :userId""")
                .param("days", daysPerWeek).param("minutes", minutesPerDay).param("sex", sex == null ? null : sex.name())
                .param("willing", willingToFollowPlan).param("bmi", bmi).param("userId", Uuids.toBytes(userId))
                .update();
    }

    /** The earliest time counts. */
    void requestDeletion(UUID userId, Instant at) {
        db.sql("""
                        UPDATE account SET deletion_requested_at = :at
                        WHERE user_id = :userId AND (deletion_requested_at IS NULL OR deletion_requested_at > :at)""")
                .param("at", Timestamp.from(at)).param("userId", Uuids.toBytes(userId)).update();
    }

    List<UUID> deletionRequestedUntil(Instant time) {
        return db.sql("SELECT user_id FROM account WHERE deletion_requested_at <= ? ORDER BY deletion_requested_at")
                .param(Timestamp.from(time)).query((row, n) -> Uuids.read(row, "user_id")).list();
    }

    /**
     * Accounts made before this time whose user never got as far as "About you". Leaves out everyone else, so that not
     * even an empty identity database could make an account in use look like a sign-up that broke off.
     */
    List<UUID> neverUsedSince(Instant time) {
        return db.sql("""
                        SELECT user_id FROM account
                        WHERE created_at < ? AND days_per_week IS NULL AND deletion_requested_at IS NULL""")
                .param(Timestamp.from(time)).query((row, n) -> Uuids.read(row, "user_id")).list();
    }

    void delete(UUID userId) {
        db.sql("DELETE FROM account WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
    }

    private static Row read(ResultSet row, int n) throws SQLException {
        String sex = row.getString("sex");
        Profile profile = new Profile(row.getInt("birth_year"), sex == null ? null : Sex.valueOf(sex),
                row.getObject("days_per_week", Integer.class), row.getObject("minutes_per_day", Integer.class),
                row.getObject("willing_to_follow_plan", Boolean.class), row.getBigDecimal("bmi"));
        Timestamp deletionRequestedAt = row.getTimestamp("deletion_requested_at");
        return new Row(new Account(Uuids.read(row, "user_id"), row.getTimestamp("created_at").toInstant(),
                ZoneId.of(row.getString("time_zone")), profile),
                deletionRequestedAt == null ? null : deletionRequestedAt.toInstant());
    }
}
