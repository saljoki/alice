package app.alice.allocation.internal;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

import app.alice.assessment.ScoreKey;
import app.alice.config.Release;
import org.jspecify.annotations.Nullable;

/**
 * Everything the rules may look at. Stored with each decision (D-65), so the decision can be explained later.
 *
 * @param scores            the latest value of each score. Questionnaires that were never asked are absent
 * @param willingToFollowPlan null when never asked, which counts as no
 * @param bmi               null when never asked. Then only perceived fitness decides
 * @param dailyStress       average of the last 14 days, or null without check-ins
 * @param dailyStressBefore average of the 14 days before those
 */
record Inputs(Map<ScoreKey, Integer> scores, int daysPerWeek, int minutesPerDay, @Nullable Boolean willingToFollowPlan,
        @Nullable BigDecimal bmi, Release.Offered offered, @Nullable Double dailyStress, @Nullable Double dailyStressBefore) {

    Inputs {
        Map<ScoreKey, Integer> copy = new EnumMap<>(ScoreKey.class);
        copy.putAll(scores);
        scores = copy;
    }

    /** A score that every user has once the onboarding questionnaires are complete. */
    int score(ScoreKey key) {
        Integer value = scores.get(key);
        if (value == null) {
            throw new IllegalStateException("The score " + key + " is missing, so no plan can be worked out");
        }
        return value;
    }

    /** A score that only some releases ask for. */
    @Nullable Integer scoreIfAsked(ScoreKey key) {
        return scores.get(key);
    }
}
