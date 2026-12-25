package app.alice.assessment;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface Assessments {

    /** The most recent value of every score the user has. Scores never asked for are absent. */
    Map<ScoreKey, Integer> latestScores(UUID userId);

    /** Every value of one score, oldest first. */
    List<DatedScore> history(UUID userId, ScoreKey key);

    record DatedScore(int value, Instant completedAt) {
    }

    /** Published inside the transaction that completes the last questionnaire of a set. */
    record SetCompleted(UUID userId, Occasion occasion) {
    }

    enum Occasion {
        ONBOARDING, WEEK_4, WEEK_8, MONTHLY
    }
}
