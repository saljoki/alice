package app.alice.safety;

import java.util.List;
import java.util.Optional;
import java.util.UUID;


public interface Safety {

    /** Yes to the safety question: records the event and says what to show. */
    SafetyNotice safetyQuestionAnsweredYes(UUID userId);

    /** S2. Call after each saved check-in, inside its transaction. {@link SafetyNotice.Display#CARD} means it fired less than 7 days ago. */
    Optional<SafetyNotice> afterCheckin(UUID userId, List<Integer> latestStressNewestFirst);

    /** S3 for the trait anxiety questionnaire. */
    Optional<SafetyNotice> afterTraitAnxiety(UUID userId, int score);

    /** S3 for perceived stress, which needs two high scores in a row. */
    Optional<SafetyNotice> afterPerceivedStress(UUID userId, List<Integer> latestScoresNewestFirst);
}
