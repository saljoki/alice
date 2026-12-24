package app.alice.assessment.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import app.alice.assessment.Assessments.DatedScore;
import app.alice.assessment.ScoreKey;
import app.alice.common.Uuids;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** All SQL of this module. */
@Repository
class AssessmentStore {

    record Draft(String questionnaire, String version, Map<String, Integer> answers, Instant startedAt, Instant expiresAt) {
    }

    /** @param answers null for the safety question, and once the retention period is over */
    record Response(UUID id, UUID userId, String questionnaire, String version, String releaseId, int occasion,
            Instant completedAt, LocalDate completedOn, @Nullable Map<String, Integer> answers) {
    }

    private final JdbcClient db;
    private final JsonMapper json;

    AssessmentStore(JdbcClient db, JsonMapper json) {
        this.db = db;
        this.json = json;
    }

    /**
     * Makes other requests that change this user's questionnaires wait until this transaction ends. Must be the first
     * statement of the transaction: MySQL shows a transaction the data as it was at its first read.
     */
    void lock(UUID userId) {
        db.sql("INSERT INTO assessment_progress (user_id) VALUES (?) ON DUPLICATE KEY UPDATE user_id = user_id")
                .param(Uuids.toBytes(userId)).update();
    }

    Schedule.Progress progress(UUID userId) {
        return db.sql("SELECT clock_started_on, finished_occasion FROM assessment_progress WHERE user_id = ?")
                .param(Uuids.toBytes(userId))
                .query((row, n) -> new Schedule.Progress(row.getObject("clock_started_on", LocalDate.class),
                        row.getObject("finished_occasion", Integer.class)))
                .optional().orElse(new Schedule.Progress(null, null));
    }

    void saveProgress(UUID userId, Schedule.Progress progress) {
        db.sql("UPDATE assessment_progress SET clock_started_on = ?, finished_occasion = ? WHERE user_id = ?")
                .params(progress.clockStartedOn(), progress.finished(), Uuids.toBytes(userId)).update();
    }

    Map<String, Draft> drafts(UUID userId) {
        Map<String, Draft> drafts = new HashMap<>();
        db.sql("SELECT * FROM questionnaire_draft WHERE user_id = ?").param(Uuids.toBytes(userId))
                .query((row, n) -> new Draft(row.getString("questionnaire_id"), row.getString("version"),
                        readAnswers(row), instant(row, "started_at"), instant(row, "expires_at")))
                .list().forEach(draft -> drafts.put(draft.questionnaire(), draft));
        return drafts;
    }

    void saveDraft(UUID userId, Draft draft) {
        db.sql("""
                INSERT INTO questionnaire_draft (user_id, questionnaire_id, version, answers, started_at, expires_at)
                VALUES (?, ?, ?, ?, ?, ?) AS new
                ON DUPLICATE KEY UPDATE version = new.version, answers = new.answers, started_at = new.started_at,
                    expires_at = new.expires_at
                """)
                .params(Uuids.toBytes(userId), draft.questionnaire(), draft.version(), json.writeValueAsString(draft.answers()),
                        utc(draft.startedAt()), utc(draft.expiresAt()))
                .update();
    }

    void deleteDraft(UUID userId, String questionnaire) {
        db.sql("DELETE FROM questionnaire_draft WHERE user_id = ? AND questionnaire_id = ?")
                .params(Uuids.toBytes(userId), questionnaire).update();
    }

    /** The latest response to each questionnaire. */
    Map<String, Response> latestResponses(UUID userId) {
        Map<String, Response> latest = new HashMap<>();
        responses(userId).forEach(response -> latest.put(response.questionnaire(), response));
        return latest;
    }

    /** Oldest first. */
    List<Response> responses(UUID userId) {
        return db.sql("SELECT * FROM questionnaire_response WHERE user_id = ? ORDER BY completed_on, completed_at")
                .param(Uuids.toBytes(userId)).query(this::response).list();
    }

    List<Response> responsesWithAnswers(String questionnaire) {
        return db.sql("SELECT * FROM questionnaire_response WHERE questionnaire_id = ? AND answers IS NOT NULL")
                .param(questionnaire).query(this::response).list();
    }

    void saveResponse(Response response) {
        db.sql("""
                INSERT INTO questionnaire_response
                    (id, user_id, questionnaire_id, version, release_id, occasion, completed_at, completed_on, answers)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)
                .params(Uuids.toBytes(response.id()), Uuids.toBytes(response.userId()), response.questionnaire(),
                        response.version(), response.releaseId(), response.occasion(), utc(response.completedAt()),
                        response.completedOn(), response.answers() == null ? null : json.writeValueAsString(response.answers()))
                .update();
    }

    /** Replaces earlier scores of the same response. */
    void saveScores(Response response, Map<ScoreKey, Integer> scores, String version, String releaseId) {
        scores.forEach((key, value) -> db.sql("""
                INSERT INTO questionnaire_score (response_id, score_key, user_id, value, version, release_id, completed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?) AS new
                ON DUPLICATE KEY UPDATE value = new.value, version = new.version, release_id = new.release_id
                """)
                .params(Uuids.toBytes(response.id()), key.name(), Uuids.toBytes(response.userId()), value, version, releaseId,
                        utc(response.completedAt()))
                .update());
    }

    Map<ScoreKey, Integer> latestScores(UUID userId) {
        Map<ScoreKey, Integer> latest = new EnumMap<>(ScoreKey.class);
        db.sql("SELECT score_key, value FROM questionnaire_score WHERE user_id = ? ORDER BY completed_at")
                .param(Uuids.toBytes(userId))
                .query(row -> {
                    latest.put(ScoreKey.valueOf(row.getString("score_key")), row.getInt("value"));
                });
        return latest;
    }

    /** Oldest first. */
    List<DatedScore> scores(UUID userId, ScoreKey key) {
        return db.sql("SELECT value, completed_at FROM questionnaire_score WHERE user_id = ? AND score_key = ? ORDER BY completed_at")
                .params(Uuids.toBytes(userId), key.name())
                .query((row, n) -> new DatedScore(row.getInt("value"), instant(row, "completed_at"))).list();
    }

    Map<ScoreKey, Integer> scoresOf(Response response) {
        Map<ScoreKey, Integer> scores = new EnumMap<>(ScoreKey.class);
        db.sql("SELECT score_key, value FROM questionnaire_score WHERE user_id = ? AND response_id = ?")
                .params(Uuids.toBytes(response.userId()), Uuids.toBytes(response.id()))
                .query(row -> {
                    scores.put(ScoreKey.valueOf(row.getString("score_key")), row.getInt("value"));
                });
        return scores;
    }

    void forgetAnswersBefore(Instant limit) {
        db.sql("UPDATE questionnaire_response SET answers = NULL WHERE completed_at < ? AND answers IS NOT NULL")
                .param(utc(limit)).update();
    }

    void deleteDraftsExpiredBefore(Instant limit) {
        db.sql("DELETE FROM questionnaire_draft WHERE expires_at < ?").param(utc(limit)).update();
    }

    void deleteAll(UUID userId) {
        for (String table : AssessmentData.TABLES) {
            db.sql("DELETE FROM " + table + " WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
        }
    }

    private Response response(ResultSet row, int n) throws SQLException {
        return new Response(Uuids.read(row, "id"), Uuids.read(row, "user_id"), row.getString("questionnaire_id"),
                row.getString("version"), row.getString("release_id"), row.getInt("occasion"), instant(row, "completed_at"),
                row.getObject("completed_on", LocalDate.class), readAnswers(row));
    }

    private @Nullable Map<String, Integer> readAnswers(ResultSet row) throws SQLException {
        return Optional.ofNullable(row.getString("answers"))
                .map(answers -> json.readValue(answers, new TypeReference<Map<String, Integer>>() {
                })).orElse(null);
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        return row.getObject(column, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
