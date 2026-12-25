package app.alice.safety.internal;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import app.alice.safety.SafetyNotice.Display;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class SafetyRulesTest {

    private static final Instant NOW = Instant.parse("2026-01-20T09:00:00Z");

    private final SafetyRules rules = new SafetyRules(new SafetyFile.S2(9, 5, 7, 7), new SafetyFile.S3(43, 27, 2, 28));

    @ParameterizedTest
    @CsvSource({
            "9 9 9 9,             false, the fourth can't be enough",
            "9 9 9 9 9,           true,  the fifth can",
            "10 9 10 9 10,        true,  above the threshold counts too",
            "9 9 9 9 8,           false, 8 doesn't count",
            "8 9 9 9 9 9 0,       true,  exactly 5 of 7",
            "8 9 9 9 9 0 0,       false, 4 of 7",
            "0 0 9 9 9 9 9,       true,  the five oldest of the 7",
            "0 0 0 9 9 9 9 9 9,   false, only 4 are among the latest 7",
            "9 9 9 9 0 0 0 9,     false, the eighth is too old",
            "9 9 9 9 9 9 9 0 0 0, true,  all 7",
    })
    void s2NeedsFiveOfTheLatestSevenAtNineOrMore(String newestFirst, boolean holds, String why) {
        assertThat(rules.sustainedHighStress(numbers(newestFirst))).as(why).isEqualTo(holds);
    }

    @Test
    void s2DoesNotHoldWithoutCheckins() {
        assertThat(rules.sustainedHighStress(List.of())).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
            ",                         SCREEN, never shown before",
            "2026-01-20T09:00:00Z,     CARD,   shown just now",
            "2026-01-13T09:00:01Z,     CARD,   a second short of 7 days",
            "2026-01-13T09:00:00Z,     SCREEN, exactly 7 days",
            "2026-01-12T09:00:00Z,     SCREEN, 8 days",
    })
    void s2FillsTheScreenAtMostEverySevenDays(Instant lastShown, Display display, String why) {
        assertThat(rules.displayOfSustainedStress(lastShown, NOW)).as(why).isEqualTo(display);
    }

    @ParameterizedTest
    @CsvSource({"21, false", "42, false", "43, true", "44, true", "84, true"})
    void s3HoldsForTraitAnxietyFrom43(int score, boolean holds) {
        assertThat(rules.highTraitAnxiety(score)).isEqualTo(holds);
    }

    @ParameterizedTest
    @CsvSource({
            "40,       false, one score can't be enough",
            "27 27,    true,  two at the threshold",
            "27 26,    false, the previous one is below",
            "26 27,    false, the latest one is below",
            "28 40 0,  true,  only the latest two count",
            "26 40 40, false, not the latest any more",
    })
    void s3NeedsTwoPerceivedStressScoresInARowFrom27(String newestFirst, boolean holds, String why) {
        assertThat(rules.repeatedHighPerceivedStress(numbers(newestFirst))).as(why).isEqualTo(holds);
        assertThat(rules.repeatedHighPerceivedStress(List.of())).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
            ",                     false",
            "2026-01-20T09:00:00Z, true",
            "2025-12-23T09:00:01Z, true",
            "2025-12-23T09:00:00Z, false",
    })
    void theCardStaysFor28DaysAfterAHighScore(Instant lastHighScore, boolean shows) {
        assertThat(rules.cardAfterHighScore(lastHighScore, NOW)).isEqualTo(shows);
    }

    private static List<Integer> numbers(String text) {
        return Arrays.stream(text.split(" ")).map(Integer::valueOf).toList();
    }
}
