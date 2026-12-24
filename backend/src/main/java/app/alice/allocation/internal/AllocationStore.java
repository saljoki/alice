package app.alice.allocation.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import app.alice.allocation.Allocation.FocusArea;
import app.alice.allocation.Allocation.Pace;
import app.alice.allocation.Allocation.Plan;
import app.alice.allocation.internal.Decision.FiredRule;
import app.alice.assessment.Assessments.Occasion;
import app.alice.common.Uuids;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class AllocationStore {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    AllocationStore(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /**
     * Makes other answers and settings changes by the same user wait until this transaction ends. It locks the user's
     * first decision, because that row never changes and exists before any answer. Someone without one needs no lock:
     * the unique keys catch two first decisions.
     */
    void lock(UUID userId) {
        jdbc.sql("SELECT MIN(seq) FROM allocation WHERE user_id = ?").param(Uuids.toBytes(userId))
                .query((row, number) -> row.getObject(1, Long.class)).optional()
                .ifPresent(first -> jdbc.sql("SELECT seq FROM allocation WHERE seq = ? FOR UPDATE").param(first)
                        .query(Long.class).single());
    }

    Optional<Stored> newest(UUID userId) {
        return jdbc.sql("SELECT * FROM allocation WHERE user_id = ? ORDER BY seq DESC LIMIT 1")
                .param(Uuids.toBytes(userId)).query(this::stored).optional();
    }

    Optional<Stored> openOffer(UUID userId) {
        return jdbc.sql("SELECT * FROM allocation WHERE user_id = ? AND offer_status = 'open'")
                .param(Uuids.toBytes(userId)).query(this::stored).optional();
    }

    Optional<Stored> offer(UUID userId, UUID id) {
        return jdbc.sql("SELECT * FROM allocation WHERE user_id = ? AND id = ? AND offer_status <> 'none'")
                .params(Uuids.toBytes(userId), Uuids.toBytes(id)).query(this::stored).optional();
    }

    Optional<Stored> lastAnswered(UUID userId) {
        return jdbc.sql("""
                SELECT * FROM allocation WHERE user_id = ? AND offer_status IN ('accepted', 'changed', 'declined')
                ORDER BY seq DESC LIMIT 1""")
                .param(Uuids.toBytes(userId)).query(this::stored).optional();
    }

    List<Stored> all(UUID userId) {
        return jdbc.sql("SELECT * FROM allocation WHERE user_id = ? ORDER BY seq")
                .param(Uuids.toBytes(userId)).query(this::stored).list();
    }

    /** @return false if a request that arrived at the same time has already stored its decision */
    boolean add(Stored decision) {
        try {
            jdbc.sql("""
                    INSERT INTO allocation (user_id, id, occasion, inputs, rules, result, release_id, decided_at,
                        offer_status, offer_reason)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                    .params(Uuids.toBytes(decision.userId()), Uuids.toBytes(decision.id()), name(decision.occasion()),
                            json.writeValueAsString(decision.inputs()), json.writeValueAsString(decision.rules()),
                            json.writeValueAsString(decision.result()), decision.releaseId(), utc(decision.decidedAt()),
                            name(decision.offerStatus()),
                            decision.offerReason() == null ? null : name(decision.offerReason()))
                    .update();
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    /** @return true for the first call only */
    boolean markShown(UUID userId, UUID id, Instant now) {
        return jdbc.sql("UPDATE allocation SET shown_at = ? WHERE user_id = ? AND id = ? AND shown_at IS NULL")
                .params(utc(now), Uuids.toBytes(userId), Uuids.toBytes(id)).update() == 1;
    }

    /** Does nothing if the offer is no longer open, so an answer is never overwritten. */
    void close(UUID userId, UUID id, OfferStatus status, Instant now) {
        jdbc.sql("UPDATE allocation SET offer_status = ?, closed_at = ? WHERE user_id = ? AND id = ? AND offer_status = 'open'")
                .params(name(status), utc(now), Uuids.toBytes(userId), Uuids.toBytes(id)).update();
    }

    Optional<Choice> choiceInForce(UUID userId) {
        return jdbc.sql("SELECT * FROM allocation_choice WHERE user_id = ? ORDER BY seq DESC LIMIT 1")
                .param(Uuids.toBytes(userId)).query(this::choice).optional();
    }

    List<Choice> allChoices(UUID userId) {
        return jdbc.sql("SELECT * FROM allocation_choice WHERE user_id = ? ORDER BY seq")
                .param(Uuids.toBytes(userId)).query(this::choice).list();
    }

    void add(Choice choice) {
        jdbc.sql("""
                INSERT INTO allocation_choice (user_id, allocation_id, made_by, plan, focus_areas, pace, days_per_week,
                    sessions_per_week, minutes_per_day, chosen_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(Uuids.toBytes(choice.userId()), Uuids.toBytes(choice.allocationId()), name(choice.madeBy()),
                        name(choice.plan().plan()), json.writeValueAsString(choice.plan().focusAreas()),
                        name(choice.plan().pace()), choice.daysPerWeek(), choice.sessionsPerWeek(),
                        choice.minutesPerDay(), utc(choice.chosenAt()))
                .update();
    }

    void deleteAll(UUID userId) {
        jdbc.sql("DELETE FROM allocation_choice WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
        jdbc.sql("DELETE FROM allocation WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
    }

    private Stored stored(ResultSet row, int number) throws SQLException {
        String reason = row.getString("offer_reason");
        return new Stored(Uuids.read(row, "user_id"), Uuids.read(row, "id"), value(Occasion.class, row.getString("occasion")),
                json.readValue(row.getString("inputs"), Inputs.class),
                json.readValue(row.getString("rules"), new TypeReference<>() {
                }),
                json.readValue(row.getString("result"), Decision.Result.class), row.getString("release_id"),
                instant(row, "decided_at"), value(OfferStatus.class, row.getString("offer_status")),
                reason == null ? null : value(OfferReason.class, reason), instant(row, "shown_at"),
                instant(row, "closed_at"));
    }

    private Choice choice(ResultSet row, int number) throws SQLException {
        List<FocusArea> focusAreas = json.readValue(row.getString("focus_areas"), new TypeReference<>() {
        });
        return new Choice(Uuids.read(row, "user_id"), Uuids.read(row, "allocation_id"),
                value(MadeBy.class, row.getString("made_by")),
                new PlanChoice(value(Plan.class, row.getString("plan")), focusAreas, value(Pace.class, row.getString("pace"))),
                row.getInt("days_per_week"), row.getInt("sessions_per_week"), row.getInt("minutes_per_day"),
                instant(row, "chosen_at"));
    }

    private static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private static <E extends Enum<E>> E value(Class<E> type, String name) {
        return Enum.valueOf(type, name.toUpperCase(Locale.ROOT));
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static @Nullable Instant instant(ResultSet row, String column) throws SQLException {
        LocalDateTime time = row.getObject(column, LocalDateTime.class);
        return time == null ? null : time.toInstant(ZoneOffset.UTC);
    }

    enum OfferStatus {
        /** Decided, but nothing to ask the user. */
        NONE,
        OPEN, ACCEPTED,
        /** Accepted after changing something. */
        CHANGED,
        DECLINED,
        /** A newer decision came before the user answered. */
        REPLACED
    }

    enum OfferReason {
        FIRST, REASSESSMENT
    }

    enum MadeBy {
        ACCEPT, DECLINE, SETTINGS
    }

    /** One decision and, if there was one, the offer that came from it. */
    record Stored(UUID userId, UUID id, Occasion occasion, Inputs inputs, List<FiredRule> rules, Decision.Result result,
            String releaseId, Instant decidedAt, OfferStatus offerStatus, @Nullable OfferReason offerReason,
            @Nullable Instant shownAt, @Nullable Instant closedAt) {
    }

    record Choice(UUID userId, UUID allocationId, MadeBy madeBy, PlanChoice plan, int daysPerWeek, int sessionsPerWeek,
            int minutesPerDay, Instant chosenAt) {
    }
}
