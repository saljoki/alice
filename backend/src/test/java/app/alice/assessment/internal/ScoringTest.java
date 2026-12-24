package app.alice.assessment.internal;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import app.alice.assessment.ScoreKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import static app.alice.assessment.ScoreKey.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScoringTest {

    /**
     * What the publications say, written down a second time and independently of the config files. A minus marks an
     * item that counts in reverse.
     */
    private record Published(String questionnaire, int lowest, int highest, int... items) {
    }

    private static Published published(ScoreKey key) {
        return switch (key) {
            case PSS10 -> new Published("pss10", 0, 40, 1, 2, 3, -4, -5, 6, -7, -8, 9, 10);
            case STICSA_STATE -> new Published("sticsa_state", 21, 84, IntStream.rangeClosed(1, 21).toArray());
            case STICSA_STATE_COGNITIVE -> new Published("sticsa_state", 10, 40, 3, 4, 5, 9, 10, 11, 13, 16, 17, 19);
            case STICSA_STATE_SOMATIC -> new Published("sticsa_state", 11, 44, 1, 2, 6, 7, 8, 12, 14, 15, 18, 20, 21);
            case STICSA_TRAIT -> new Published("sticsa_trait", 21, 84, IntStream.rangeClosed(1, 21).toArray());
            case STICSA_TRAIT_COGNITIVE -> new Published("sticsa_trait", 10, 40, 3, 4, 5, 9, 10, 11, 13, 16, 17, 19);
            case STICSA_TRAIT_SOMATIC -> new Published("sticsa_trait", 11, 44, 1, 2, 6, 7, 8, 12, 14, 15, 18, 20, 21);
            case EXTRAVERSION -> new Published("mini_ipip", 4, 20, 1, -6, 11, -16);
            case AGREEABLENESS -> new Published("mini_ipip", 4, 20, 2, -7, 12, -17);
            case CONSCIENTIOUSNESS -> new Published("mini_ipip", 4, 20, 3, -8, 13, -18);
            case NEUROTICISM -> new Published("mini_ipip", 4, 20, 4, -9, 14, -19);
            case OPENNESS -> new Published("mini_ipip", 4, 20, 5, -10, -15, -20);
            case AUTONOMY -> new Published("ryff42", 7, 42, 1, 7, -13, -19, 25, -31, 37);
            case ENVIRONMENTAL_MASTERY -> new Published("ryff42", 7, 42, 2, -8, -14, 20, -26, -32, 38);
            case PERSONAL_GROWTH -> new Published("ryff42", 7, 42, -3, 9, -15, 21, -27, 33, -39);
            case POSITIVE_RELATIONS -> new Published("ryff42", 7, 42, 4, -10, -16, 22, 28, -34, 40);
            case PURPOSE_IN_LIFE -> new Published("ryff42", 7, 42, -5, 11, -17, -23, 29, 35, -41);
            case SELF_ACCEPTANCE -> new Published("ryff42", 7, 42, 6, 12, -18, 24, -30, -36, 42);
            case LACK_OF_INTEREST -> new Published("mcoi", 3, 18, 1, 2, 3);
            case HYPERCOMPETITIVE -> new Published("mcoi", 3, 18, 4, 5, 6);
            case ANXIETY_DRIVEN_AVOIDANCE -> new Published("mcoi", 3, 18, 7, 8, 9);
            case SELF_DEVELOPMENTAL -> new Published("mcoi", 3, 18, 10, 11, 12);
            case IMAGERY -> new Published("vviq", 16, 80, IntStream.rangeClosed(1, 16).toArray());
            case LIFE_MONEY -> new Published("life_areas", 0, 10, 1);
            case LIFE_WORK -> new Published("life_areas", 0, 10, 2);
            case LIFE_UNCERTAINTY -> new Published("life_areas", 0, 10, 3);
            case LIFE_HEALTH -> new Published("life_areas", 0, 10, 4);
            case LIFE_OTHER -> new Published("life_areas", 0, 10, 5);
            case ACTIVE_DAYS -> new Published("active_days", 0, 7, 1);
            case LONELINESS -> new Published("loneliness", 3, 9, 1, 2, 3);
            case PERCEIVED_FITNESS -> new Published("fitness", 1, 7, 1);
        };
    }

    @ParameterizedTest
    @EnumSource
    void lowestAndHighestAnswersReachTheEndsOfThePublishedRange(ScoreKey key) {
        Published published = published(key);
        Questionnaire questionnaire = RealConfig.QUESTIONNAIRES.get(published.questionnaire());
        int bottom = questionnaire.scale().lowest();
        int top = questionnaire.scale().highest();
        List<Integer> reversed = reversed(published);

        assertThat(score(questionnaire, number -> reversed.contains(number) ? top : bottom)).containsEntry(key, published.lowest());
        assertThat(score(questionnaire, number -> reversed.contains(number) ? bottom : top)).containsEntry(key, published.highest());
    }

    @ParameterizedTest
    @EnumSource
    void theMiddleOfTheScaleGivesTheMiddleOfTheRange(ScoreKey key) {
        Published published = published(key);
        Questionnaire questionnaire = RealConfig.QUESTIONNAIRES.get(published.questionnaire());
        int bothEnds = questionnaire.scale().lowest() + questionnaire.scale().highest();

        // A scale with an even number of answers has no middle one, so the two around it must mirror each other.
        int below = score(questionnaire, number -> bothEnds / 2).get(key);
        int above = score(questionnaire, number -> bothEnds - bothEnds / 2).get(key);

        assertThat(below + above).isEqualTo(published.lowest() + published.highest());
    }

    /** Raises one item after another by one point, and checks every score of the questionnaire each time. */
    @ParameterizedTest
    @EnumSource
    void eachItemCountsOnceInItsOwnDirectionAndNoOtherItemCounts(ScoreKey key) {
        Published published = published(key);
        Questionnaire questionnaire = RealConfig.QUESTIONNAIRES.get(published.questionnaire());
        int bottom = questionnaire.scale().lowest();
        int before = score(questionnaire, number -> bottom).get(key);

        for (int raised = 1; raised <= questionnaire.items().size(); raised++) {
            int item = raised;
            int expected = Arrays.stream(published.items()).filter(each -> Math.abs(each) == item).map(Integer::signum).sum();
            assertThat(score(questionnaire, number -> number == item ? bottom + 1 : bottom).get(key) - before)
                    .as("%s, item %d", key, item).isEqualTo(expected);
        }
    }

    @ParameterizedTest
    @EnumSource
    void noAnswersLeaveThePublishedRange(ScoreKey key) {
        Published published = published(key);
        Questionnaire questionnaire = RealConfig.QUESTIONNAIRES.get(published.questionnaire());
        Random random = new Random(20261224);

        for (int run = 0; run < 2_000; run++) {
            assertThat(score(questionnaire, number -> random.nextInt(questionnaire.scale().lowest(),
                    questionnaire.scale().highest() + 1)).get(key)).isBetween(published.lowest(), published.highest());
        }
    }

    @ParameterizedTest
    @MethodSource
    void workedExamples(String id, List<Integer> answers, Map<ScoreKey, Integer> expected) {
        assertThat(score(RealConfig.QUESTIONNAIRES.get(id), number -> answers.get(number - 1))).isEqualTo(expected);
    }

    static Stream<Arguments> workedExamples() {
        return Stream.of(
                Arguments.of("pss10", List.of(3, 2, 4, 1, 2, 3, 2, 1, 3, 2), Map.of(PSS10, 27)),
                Arguments.of("sticsa_state", List.of(2, 3, 3, 2, 2, 1, 1, 2, 3, 3, 2, 1, 3, 2, 1, 2, 2, 2, 3, 2, 1),
                        Map.of(STICSA_STATE, 43, STICSA_STATE_COGNITIVE, 25, STICSA_STATE_SOMATIC, 18)),
                Arguments.of("sticsa_trait", List.of(2, 2, 3, 2, 2, 1, 1, 2, 2, 3, 2, 1, 3, 2, 1, 2, 2, 2, 3, 2, 1),
                        Map.of(STICSA_TRAIT, 41, STICSA_TRAIT_COGNITIVE, 24, STICSA_TRAIT_SOMATIC, 17)),
                Arguments.of("mini_ipip", List.of(4, 5, 4, 2, 3, 2, 1, 3, 4, 2, 3, 4, 5, 2, 1, 2, 2, 1, 3, 1),
                        Map.of(EXTRAVERSION, 15, AGREEABLENESS, 18, CONSCIENTIOUSNESS, 17, NEUROTICISM, 9, OPENNESS, 17)),
                // Without reversing, every trait would be 20.
                Arguments.of("mini_ipip", all(20, 5),
                        Map.of(EXTRAVERSION, 12, AGREEABLENESS, 12, CONSCIENTIOUSNESS, 12, NEUROTICISM, 12, OPENNESS, 8)),
                // Environmental mastery would be 27 with the common key that forgets to reverse item 8.
                Arguments.of("ryff42", all(42, 6), Map.of(AUTONOMY, 27, ENVIRONMENTAL_MASTERY, 22, PERSONAL_GROWTH, 22,
                        POSITIVE_RELATIONS, 27, PURPOSE_IN_LIFE, 22, SELF_ACCEPTANCE, 27)),
                Arguments.of("ryff42", ryffWithLowPositiveRelations(), Map.of(AUTONOMY, 35, ENVIRONMENTAL_MASTERY, 35,
                        PERSONAL_GROWTH, 35, POSITIVE_RELATIONS, 20, PURPOSE_IN_LIFE, 35, SELF_ACCEPTANCE, 35)),
                Arguments.of("mcoi", List.of(2, 1, 2, 5, 4, 4, 3, 2, 2, 6, 5, 5), Map.of(LACK_OF_INTEREST, 5,
                        HYPERCOMPETITIVE, 13, ANXIETY_DRIVEN_AVOIDANCE, 7, SELF_DEVELOPMENTAL, 16)),
                Arguments.of("vviq", all(16, 2), Map.of(IMAGERY, 32)),
                Arguments.of("active_days", List.of(1), Map.of(ACTIVE_DAYS, 1)),
                Arguments.of("loneliness", List.of(2, 2, 2), Map.of(LONELINESS, 6)),
                Arguments.of("fitness", List.of(3), Map.of(PERCEIVED_FITNESS, 3)),
                Arguments.of("life_areas", List.of(1, 2, 3, 4, 10), Map.of(LIFE_MONEY, 1, LIFE_WORK, 2, LIFE_UNCERTAINTY, 3,
                        LIFE_HEALTH, 4, LIFE_OTHER, 10)));
    }

    /** The direction of a scale can't be seen from its range, so these check it by what the top answer says. */
    @Test
    void highScoresMeanWhatTheirNamesSay() {
        assertThat(RealConfig.QUESTIONNAIRES.get("vviq").scale().describe(5)).isEqualTo("Like really seeing it");
        assertThat(score(RealConfig.QUESTIONNAIRES.get("vviq"), number -> 5)).containsEntry(IMAGERY, 80);
        assertThat(RealConfig.QUESTIONNAIRES.get("ryff42").scale().describe(6)).isEqualTo("Strongly agree");
        assertThat(RealConfig.QUESTIONNAIRES.get("mini_ipip").items().get(3).text()).contains("mood swings");
        assertThat(score(RealConfig.QUESTIONNAIRES.get("mini_ipip"), number -> number == 4 || number == 14 ? 5 : 1))
                .containsEntry(NEUROTICISM, 20);
    }

    @Test
    void refusesToScoreIncompleteOrImpossibleAnswers() {
        Questionnaire pss10 = RealConfig.QUESTIONNAIRES.get("pss10");
        Map<String, Integer> answers = answers(pss10, number -> 2);
        Map<String, Integer> incomplete = new HashMap<>(answers);
        incomplete.remove("q7");
        Map<String, Integer> impossible = new HashMap<>(answers);
        impossible.put("q7", 5);

        assertThatThrownBy(() -> Scoring.score(pss10, incomplete)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Scoring.score(pss10, impossible)).isInstanceOf(IllegalArgumentException.class);
    }

    private static Map<ScoreKey, Integer> score(Questionnaire questionnaire, IntUnaryOperator answerByNumber) {
        return Scoring.score(questionnaire, answers(questionnaire, answerByNumber));
    }

    static Map<String, Integer> answers(Questionnaire questionnaire, IntUnaryOperator answerByNumber) {
        Map<String, Integer> answers = new HashMap<>();
        questionnaire.items().forEach(item -> answers.put(item.id(), answerByNumber.applyAsInt(item.number())));
        return answers;
    }

    private static List<Integer> reversed(Published published) {
        return Arrays.stream(published.items()).filter(item -> item < 0).map(Math::abs).boxed().toList();
    }

    private static List<Integer> all(int items, int answer) {
        return IntStream.range(0, items).mapToObj(i -> answer).toList();
    }

    private static List<Integer> ryffWithLowPositiveRelations() {
        List<Integer> reversed = List.of(3, 5, 8, 10, 13, 14, 15, 16, 17, 18, 19, 23, 26, 27, 30, 31, 32, 34, 36, 39, 41);
        Map<Integer, Integer> exceptions = Map.of(4, 3, 10, 5, 16, 4, 22, 3, 28, 3, 34, 4, 40, 3);
        return IntStream.rangeClosed(1, 42)
                .map(number -> exceptions.getOrDefault(number, reversed.contains(number) ? 2 : 5)).boxed().toList();
    }
}
