package app.alice.safety;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The triggers that lead to signposting. They run for every user on every relevant input.
 *
 * <p>Each trigger is recorded once. Reporting the same cause again gives the same answer without a second record, so
 * callers may repeat a call when a request is repeated.
 */
public interface Safety {

    /**
     * S1. Records the event and says what to show.
     *
     * @param answer tells this answer from the user's other answers to the question
     */
    SafetyNotice safetyQuestionAnsweredYes(UUID userId, String answer);

    /**
     * S2. Call after each saved check-in, inside its transaction and while no other check-in of this user can be saved.
     * {@link SafetyNotice.Display#CARD} means the full screen was already shown within the last 7 days.
     *
     * @param recordedAt when the user entered the check-in, which tells a repeated request from a new entry
     */
    Optional<SafetyNotice> afterCheckin(UUID userId, Instant recordedAt, RecentStress recentStress);

    /**
     * S3 for the trait anxiety questionnaire.
     *
     * @param responseId the finished questionnaire with this score
     */
    Optional<SafetyNotice> afterTraitAnxiety(UUID userId, UUID responseId, int score);

    /**
     * S3 for perceived stress, which needs two high scores in a row.
     *
     * @param responseId the finished questionnaire with the newest score
     */
    Optional<SafetyNotice> afterPerceivedStress(UUID userId, UUID responseId, List<Integer> latestScoresNewestFirst);
}
