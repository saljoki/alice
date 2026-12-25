package app.alice.safety.internal;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import app.alice.safety.SafetyNotice.Display;
import org.jspecify.annotations.Nullable;

/** The trigger rules (spec section 7, D-37, D-38), without any storage. */
record SafetyRules(SafetyFile.S2 s2, SafetyFile.S3 s3) {

    /** S2. Looks only at the latest check-ins, so it can hold as soon as there are enough high ones. */
    boolean sustainedHighStress(List<Integer> stressNewestFirst) {
        return stressNewestFirst.stream()
                .limit(s2.outOfLatest())
                .filter(stress -> stress >= s2.stressAtLeast())
                .count() >= s2.checkinsNeeded();
    }

    /** How to show S2 while it holds. */
    Display displayOfSustainedStress(@Nullable Instant lastFullScreen, Instant now) {
        return lastFullScreen == null || !withinDays(lastFullScreen, now, s2.fullScreenAgainAfterDays())
                ? Display.SCREEN : Display.CARD;
    }

    /** S3 for trait anxiety. */
    boolean highTraitAnxiety(int score) {
        return score >= s3.traitAnxietyAtLeast();
    }

    /** S3 for perceived stress: every one of the latest scores is high, and there are enough of them. */
    boolean repeatedHighPerceivedStress(List<Integer> scoresNewestFirst) {
        return scoresNewestFirst.size() >= s3.perceivedStressInARow() && latestPerceivedStress(scoresNewestFirst).stream()
                .allMatch(score -> score >= s3.perceivedStressAtLeast());
    }

    List<Integer> latestPerceivedStress(List<Integer> scoresNewestFirst) {
        return scoresNewestFirst.stream().limit(s3.perceivedStressInARow()).toList();
    }

    /** Whether the help card still stays on Home because of a high questionnaire score. */
    boolean cardAfterHighScore(@Nullable Instant lastHighScore, Instant now) {
        return lastHighScore != null && withinDays(lastHighScore, now, s3.cardForDays());
    }

    private static boolean withinDays(Instant start, Instant now, int days) {
        return now.isBefore(start.plus(Duration.ofDays(days)));
    }
}
