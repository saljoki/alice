package app.alice.allocation.internal;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.alice.allocation.Allocation.Breathing;
import app.alice.allocation.Allocation.Condition;
import app.alice.allocation.Allocation.FocusArea;
import app.alice.allocation.Allocation.Journalling;
import app.alice.allocation.Allocation.LifeArea;
import app.alice.allocation.Allocation.Need;
import app.alice.allocation.Allocation.Pace;
import app.alice.allocation.Allocation.Plan;
import app.alice.allocation.internal.Decision.FiredRule;
import app.alice.allocation.internal.Decision.StartToRun;
import app.alice.allocation.internal.Decision.StyleLine;
import app.alice.allocation.internal.Decision.WhyLine;
import app.alice.assessment.Assessments.Occasion;
import app.alice.assessment.ScoreKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static app.alice.allocation.internal.Person.average;
import static app.alice.allocation.internal.Person.suitedToCalm;
import static app.alice.assessment.ScoreKey.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AllocationRulesTest {

    private static final AllocationRules RULES = new AllocationRules(
            Person.FILES.load("allocation.yaml", AllocationConfig.class),
            new ToneRules(Person.FILES.load("tone.yaml", ToneFile.class).rules()));

    // R01 to R03

    @ParameterizedTest
    @CsvSource({"0,43,LOW,R01", "13,43,LOW,R01", "14,43,MODERATE,R02", "26,43,MODERATE,R02", "27,43,ELEVATED,R03",
            "40,21,ELEVATED,R03", "0,44,ELEVATED,R03", "13,45,ELEVATED,R03", "26,44,ELEVATED,R03", "27,44,ELEVATED,R03"})
    void needBand(int perceivedStress, int stateAnxiety, Need need, String rule) {
        Decision decision = decide(average().with(PSS10, perceivedStress).with(STICSA_STATE, stateAnxiety));

        assertThat(decision.result().need()).isEqualTo(need);
        assertThat(fired(decision)).contains(rule).doesNotContainAnyElementsOf(
                List.of("R01", "R02", "R03").stream().filter(other -> !other.equals(rule)).toList());
    }

    // R04 to R06

    @ParameterizedTest
    @CsvSource({"14,true,false", "15,true,true", "16,true,true", "15,false,false", "20,,false"})
    void structureNeedsBothConscientiousnessAndWillingness(int conscientiousness, Boolean willing, boolean suited) {
        Decision decision = decide(suitedToCalm().with(CONSCIENTIOUSNESS, conscientiousness).willing(willing));

        assertThat(decision.result().structureSuited()).isEqualTo(suited);
        assertThat(fired(decision).contains("R04")).isEqualTo(suited);
        assertThat(plan(decision)).isEqualTo(suited ? Plan.CALM : Plan.FLEXIBLE);
        assertThat(fired(decision)).contains(suited ? "R05" : "R06").doesNotContain(suited ? "R06" : "R05");
    }

    @Test
    void theCalmProgrammeNeedsElevatedNeed() {
        assertThat(plan(decide(suitedToCalm().with(PSS10, 26)))).isEqualTo(Plan.FLEXIBLE);
        assertThat(plan(decide(suitedToCalm().with(PSS10, 27)))).isEqualTo(Plan.CALM);
        assertThat(plan(decide(suitedToCalm().with(PSS10, 0).with(STICSA_STATE, 44)))).isEqualTo(Plan.CALM);
    }

    @Test
    void withoutACalmProgrammeElevatedNeedGetsTheFlexiblePlanAndIsStillRecorded() {
        Person person = average().with(PSS10, 30).with(CONSCIENTIOUSNESS, 16).willing(true);
        Decision decision = decide(person);

        assertThat(plan(decision)).isEqualTo(Plan.FLEXIBLE);
        assertThat(decision.result().need()).isEqualTo(Need.ELEVATED);
        assertThat(decision.result().why()).doesNotContain(WhyLine.PROGRAMME);
        assertThat(rule(decision, "R05").outcome()).contains("D-45");
    }

    // R07 against R23

    @ParameterizedTest
    @CsvSource({"14,39,STANDARD,5", "15,39,GENTLER,3", "16,21,GENTLER,3", "14,40,GENTLER,3", "4,41,GENTLER,3"})
    void gentlerPaceInTheCalmProgramme(int neuroticism, int traitAnxiety, Pace pace, int sessions) {
        Decision decision = decide(suitedToCalm().with(NEUROTICISM, neuroticism).with(STICSA_TRAIT, traitAnxiety));

        assertThat(decision.result().recommended().pace()).isEqualTo(pace);
        assertThat(decision.result().sessionsPerWeek()).isEqualTo(sessions);
        assertThat(fired(decision).contains("R07")).isEqualTo(pace == Pace.GENTLER);
    }

    @ParameterizedTest
    @CsvSource({"1,12,3,GENTLER", "2,12,3,GENTLER", "3,12,3,GENTLER", "4,12,4,STANDARD", "5,12,5,STANDARD", "7,12,5,STANDARD",
            "3,15,3,GENTLER", "4,15,3,GENTLER", "7,15,3,GENTLER"})
    void theLowerNumberOfCalmSessionsWins(int days, int neuroticism, int sessions, Pace pace) {
        Decision.Result result = decide(suitedToCalm().with(NEUROTICISM, neuroticism).withTime(days, 30)).result();

        assertThat(result.sessionsPerWeek()).isEqualTo(sessions);
        assertThat(result.recommended().pace()).isEqualTo(pace);
    }

    @ParameterizedTest
    @CsvSource({"1,1", "2,2", "3,3", "4,3", "7,3"})
    void theFlexiblePlanHasAtMostThreeActivitiesAWeek(int days, int sessions) {
        assertThat(decide(average().withTime(days, 30)).result().sessionsPerWeek()).isEqualTo(sessions);
        assertThat(decide(average().withTime(days, 30).with(NEUROTICISM, 20)).result().sessionsPerWeek()).isEqualTo(sessions);
    }

    @ParameterizedTest
    @CsvSource({"15,true,false", "19,true,false", "20,false,false", "44,false,false", "45,false,true", "120,false,true"})
    void timePerDay(int minutes, boolean shortestOnly, boolean extendedPractice) {
        Decision.Result result = decide(average().withTime(3, minutes)).result();

        assertThat(result.minutesPerDay()).isEqualTo(minutes);
        assertThat(result.shortestVersionsOnly()).isEqualTo(shortestOnly);
        assertThat(result.extendedPractice()).isEqualTo(extendedPractice);
    }

    // R08 to R10

    @ParameterizedTest
    @CsvSource({"0,5,22,MOVE", "1,5,22,MOVE", "2,5,22,CALM", "2,6,22,CONNECT", "2,9,42,CONNECT", "2,5,21,CONNECT",
            "2,3,7,CONNECT", "2,6,21,CONNECT", "1,6,22,MOVE+CONNECT", "1,5,21,MOVE+CONNECT", "0,9,7,MOVE+CONNECT"})
    void focusAreas(int activeDays, int loneliness, int positiveRelations, String expected) {
        Decision decision = decide(average().with(ACTIVE_DAYS, activeDays).with(LONELINESS, loneliness)
                .with(POSITIVE_RELATIONS, positiveRelations));

        List<FocusArea> areas = Arrays.stream(expected.split("\\+")).map(FocusArea::valueOf).toList();
        assertThat(decision.result().recommended().focusAreas()).isEqualTo(areas);
        assertThat(fired(decision).contains("R08")).isEqualTo(areas.contains(FocusArea.MOVE));
        assertThat(fired(decision).contains("R09")).isEqualTo(areas.contains(FocusArea.CONNECT));
        assertThat(fired(decision).contains("R10")).isEqualTo(areas.contains(FocusArea.CALM));
    }

    // R11 and R22

    @Test
    void offersAnAddOnFromSevenHighestRatedFirst() {
        Person person = average().whenEverythingIsOffered().with(LIFE_MONEY, 7).with(LIFE_WORK, 6).with(LIFE_HEALTH, 9);
        Decision.Result result = decide(person).result();

        assertThat(result.addOnAreas()).containsExactly(LifeArea.HEALTH, LifeArea.MONEY);
        assertThat(result.addOnFirst()).containsExactly(LifeArea.HEALTH);
    }

    @Test
    void theUserChoosesWhenLifeAreasTie() {
        Person person = average().whenEverythingIsOffered().with(LIFE_OTHER, 8).with(LIFE_WORK, 8).with(LIFE_MONEY, 7);
        Decision decision = decide(person);

        assertThat(decision.result().addOnAreas()).containsExactly(LifeArea.WORK, LifeArea.OTHER, LifeArea.MONEY);
        assertThat(decision.result().addOnFirst()).containsExactly(LifeArea.WORK, LifeArea.OTHER);
        assertThat(rule(decision, "R11").outcome()).isEqualTo("the user chooses between work, other");
    }

    @Test
    void noAddOnBelowSevenOrWhenNotAskedOrNotOffered() {
        Person low = average().whenEverythingIsOffered().with(LIFE_MONEY, 6).with(LIFE_HEALTH, 0);
        assertThat(decide(low).result().addOnAreas()).isEmpty();
        assertThat(fired(decide(low))).doesNotContain("R11", "R22");
        assertThat(decide(average().whenEverythingIsOffered()).result().addOnAreas()).isEmpty();
        assertThat(decide(average().with(LIFE_MONEY, 10)).result().addOnAreas()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"5,14,2,4", "5,15,1,8", "4,14,2,4", "3,14,1,8"})
    void addOnPaceFollowsTheGentlerPaceAndFewDays(int days, int neuroticism, int perWeek, int weeks) {
        Person person = average().whenEverythingIsOffered().with(LIFE_HEALTH, 7).with(NEUROTICISM, neuroticism).withTime(days, 30);
        Decision decision = decide(person);

        assertThat(decision.result().addOnSchedule()).isEqualTo(new AllocationConfig.Schedule(perWeek, weeks));
        assertThat(rule(decision, "R22").outcome()).contains("no body scan");
    }

    // R12

    @ParameterizedTest
    @EnumSource(value = Occasion.class, names = {"WEEK_4", "WEEK_8"})
    void weeksFourAndEightAlwaysCheckAgain(Occasion occasion) {
        assertThat(RULES.reallocationCheck(occasion, average().inputs(), average().inputs())).isPresent();
    }

    @ParameterizedTest
    @CsvSource({"10,14,false", "10,15,true", "10,16,true", "10,6,false", "10,5,true"})
    void perceivedStressHasToMoveByFive(int before, int now, boolean expected) {
        assertThat(RULES.reallocationCheck(Occasion.MONTHLY, average().with(PSS10, before).inputs(),
                average().with(PSS10, now).inputs()).isPresent()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"3.0,4.9,false", "3.0,5.0,true", "3.0,5.1,true", "7.0,5.1,false", "7.0,5.0,true", ",9.0,false", "9.0,,false"})
    void dailyStressHasToMoveByTwo(Double before, Double now, boolean expected) {
        assertThat(RULES.reallocationCheck(Occasion.MONTHLY, average().inputs(),
                average().withDailyStress(before, now).inputs()).isPresent()).isEqualTo(expected);
    }

    /** Averages over 3 days: 5/3 and 11/3 are exactly two points apart. */
    @ParameterizedTest
    @CsvSource({"5,11,true", "11,5,true", "7,13,true", "5,10,false", "10,5,false"})
    void dailyStressAveragesExactlyTwoApartCount(int sumBefore, int sumNow, boolean expected) {
        assertThat(RULES.reallocationCheck(Occasion.MONTHLY, average().inputs(),
                average().withDailyStress(sumBefore / 3.0, sumNow / 3.0).inputs()).isPresent()).isEqualTo(expected);
    }

    @Test
    void aFirstAnswerToANewQuestionChecksAgain() {
        Person before = average();
        for (Person now : List.of(before.with(IMAGERY, 50), before.willing(false), before.withBmi("22.0"))) {
            assertThat(RULES.reallocationCheck(Occasion.MONTHLY, before.inputs(), now.inputs())).isPresent();
            assertThat(RULES.reallocationCheck(Occasion.MONTHLY, now.inputs(), now.inputs())).isEmpty();
            assertThat(RULES.reallocationCheck(Occasion.MONTHLY, now.inputs(), before.inputs())).isEmpty();
        }
    }

    // R13

    @ParameterizedTest
    @CsvSource({"5,2,,5,30,RUN_5K", "4,2,,5,30,RUN_3K", "5,1,,5,30,RUN_3K", "3,2,,5,30,RUN_3K", "2,2,,5,30,WALK_3K",
            "5,2,29.9,5,30,RUN_5K", "5,2,30,5,30,WALK_5K", "5,2,30.1,5,30,WALK_5K", "4,2,30,5,30,WALK_3K",
            "5,1,30,5,30,WALK_3K", "5,2,,3,30,RUN_5K", "5,2,,2,30,JUST_WALK", "5,2,,3,15,JUST_WALK"})
    void startToRunVersion(int fitness, int activeDays, String bmi, int days, int minutes, StartToRun expected) {
        Decision decision = decide(average().with(PERCEIVED_FITNESS, fitness).with(ACTIVE_DAYS, activeDays).withBmi(bmi)
                .withTime(days, minutes));

        assertThat(decision.result().startToRun()).isEqualTo(expected);
        assertThat(rule(decision, "R13").outcome()).contains("not offered");
    }

    // R17 with D-51

    @Test
    void expressiveWritingNeedsBothItsConditions() {
        assertThat(journalling(average().with(OPENNESS, 15).with(NEUROTICISM, 14))).containsExactly(Journalling.EXPRESSIVE);
        assertThat(journalling(average().with(OPENNESS, 14).with(NEUROTICISM, 14))).containsExactly(Journalling.BRIEF_PROMPTED);
        assertThat(journalling(average().with(OPENNESS, 15).with(NEUROTICISM, 15))).containsExactly(Journalling.GRATITUDE);
    }

    @ParameterizedTest
    @CsvSource({"NEUROTICISM,14,BRIEF_PROMPTED", "NEUROTICISM,15,GRATITUDE", "POSITIVE_RELATIONS,22,BRIEF_PROMPTED",
            "POSITIVE_RELATIONS,21,GRATITUDE", "SELF_ACCEPTANCE,22,BRIEF_PROMPTED", "SELF_ACCEPTANCE,21,GRATITUDE",
            "PURPOSE_IN_LIFE,22,BRIEF_PROMPTED", "PURPOSE_IN_LIFE,21,BEST_POSSIBLE_SELF",
            "PERSONAL_GROWTH,22,BRIEF_PROMPTED", "PERSONAL_GROWTH,21,BEST_POSSIBLE_SELF"})
    void oneConditionIsEnoughForTheOtherTypes(ScoreKey score, int value, Journalling expected) {
        assertThat(journalling(average().with(score, value))).containsExactly(expected);
    }

    @Test
    void briefPromptsCountTheirOwnConditions() {
        Person low = average().with(CONSCIENTIOUSNESS, 9).with(OPENNESS, 9).with(SELF_ACCEPTANCE, 21);
        assertThat(journalling(low)).containsExactly(Journalling.BRIEF_PROMPTED);
        assertThat(journalling(low.with(OPENNESS, 10))).containsExactly(Journalling.GRATITUDE, Journalling.BRIEF_PROMPTED);
        assertThat(journalling(low.with(OPENNESS, 10).with(CONSCIENTIOUSNESS, 10))).containsExactly(Journalling.GRATITUDE);
    }

    @Test
    void theMostConditionsWin() {
        assertThat(journalling(average().with(NEUROTICISM, 15).with(SELF_ACCEPTANCE, 21).with(PERSONAL_GROWTH, 21)))
                .containsExactly(Journalling.GRATITUDE);
        assertThat(journalling(average().with(OPENNESS, 15).with(SELF_ACCEPTANCE, 21))).containsExactly(Journalling.EXPRESSIVE);
    }

    @Test
    void theUserChoosesOnATieUnlessConscientiousnessFavoursBestPossibleSelf() {
        Person tie = average().with(SELF_ACCEPTANCE, 21).with(PERSONAL_GROWTH, 21);
        assertThat(journalling(tie.with(CONSCIENTIOUSNESS, 14)))
                .containsExactly(Journalling.GRATITUDE, Journalling.BEST_POSSIBLE_SELF);
        assertThat(journalling(tie.with(CONSCIENTIOUSNESS, 15))).containsExactly(Journalling.BEST_POSSIBLE_SELF);

        Person withoutBestSelf = average().with(OPENNESS, 15).with(SELF_ACCEPTANCE, 21).with(POSITIVE_RELATIONS, 21);
        assertThat(journalling(withoutBestSelf.with(CONSCIENTIOUSNESS, 15)))
                .containsExactly(Journalling.EXPRESSIVE, Journalling.GRATITUDE);
    }

    @Test
    void conscientiousnessAloneNeverCausesBestPossibleSelf() {
        assertThat(journalling(average().with(CONSCIENTIOUSNESS, 20))).containsExactly(Journalling.BRIEF_PROMPTED);
        assertThat(journalling(average().with(CONSCIENTIOUSNESS, 20).with(PERSONAL_GROWTH, 21).with(SELF_ACCEPTANCE, 21)
                .with(POSITIVE_RELATIONS, 21))).containsExactly(Journalling.GRATITUDE);
    }

    // D-50

    @ParameterizedTest
    @CsvSource({"43,39,4,CYCLIC_SIGHING", "44,21,4,BOX", "21,40,4,BOX", "43,39,3,RESONANCE", "43,39,1,RESONANCE",
            "44,40,1,BOX"})
    void breathing(int stateAnxiety, int traitAnxiety, int fitness, Breathing expected) {
        assertThat(decide(average().with(STICSA_STATE, stateAnxiety).with(STICSA_TRAIT, traitAnxiety)
                .with(PERCEIVED_FITNESS, fitness)).result().breathing()).isEqualTo(expected);
    }

    // R19 to R21

    @Test
    void imageryOnlyFromThirtyThreeAndNeverWithoutAnAnswer() {
        assertThat(decide(average()).result().imagery()).isFalse();
        assertThat(decide(average().with(IMAGERY, 32)).result().imagery()).isFalse();
        assertThat(decide(average().with(IMAGERY, 33)).result().imagery()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"4,,false", "3,,true", "4,29.9,false", "4,30,true", "4,30.1,true", "3,20,true"})
    void chairMovement(int fitness, String bmi, boolean expected) {
        Decision decision = decide(average().with(PERCEIVED_FITNESS, fitness).withBmi(bmi));
        assertThat(decision.result().chairMovement()).isEqualTo(expected);
        assertThat(fired(decision).contains("R20")).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"39,false", "40,true", "41,true"})
    void higherTraitAnxietyGetsShorterMeditationsAndNoExtendedPractice(int traitAnxiety, boolean expected) {
        Decision decision = decide(average().with(STICSA_TRAIT, traitAnxiety).withTime(5, 60));
        assertThat(decision.result().shorterMeditations()).isEqualTo(expected);
        assertThat(decision.result().extendedPractice()).isEqualTo(!expected);
        assertThat(fired(decision).contains("R21")).isEqualTo(expected);
    }

    // Conditions named in the catalogue

    @ParameterizedTest
    @CsvSource({"ACTIVE_DAYS,2,1,LOW_ACTIVITY", "LONELINESS,5,6,LONELY", "POSITIVE_RELATIONS,22,21,LOW_POSITIVE_RELATIONS",
            "STICSA_STATE,43,44,HIGHER_ANXIETY", "STICSA_TRAIT,39,40,HIGHER_ANXIETY", "PERCEIVED_FITNESS,4,3,LOWER_FITNESS",
            "CONSCIENTIOUSNESS,10,9,LOW_CONSCIENTIOUSNESS", "OPENNESS,10,9,LOW_OPENNESS", "SELF_ACCEPTANCE,22,21,LOW_SELF_ACCEPTANCE"})
    void catalogueConditions(ScoreKey score, int justNot, int just, Condition condition) {
        assertThat(decide(average().with(score, justNot)).result().recommendedFor()).isEmpty();
        assertThat(decide(average().with(score, just)).result().recommendedFor()).containsExactly(condition);
    }

    @ParameterizedTest
    @CsvSource({",false", "6.9,false", "7.0,true", "7.1,true"})
    void highDailyStress(Double average, boolean expected) {
        assertThat(decide(average().withDailyStress(null, average)).result().recommendedFor()
                .contains(Condition.HIGH_DAILY_STRESS)).isEqualTo(expected);
    }

    // "Your style" and "Why this plan"

    @Test
    void styleHasUpToThreeLinesAndANeutralOneWhenNothingStandsOut() {
        assertThat(decide(average()).result().style()).containsExactly(StyleLine.NEUTRAL);
        assertThat(decide(average().with(CONSCIENTIOUSNESS, 15).with(ACTIVE_DAYS, 1).with(LONELINESS, 6)
                .with(EXTRAVERSION, 15)).result().style())
                .containsExactly(StyleLine.CLEAR_PLAN, StyleLine.MOVE_AND_CONNECT, StyleLine.OUTGOING);
        assertThat(decide(average().with(CONSCIENTIOUSNESS, 9).with(EXTRAVERSION, 9)).result().style())
                .containsExactly(StyleLine.ROOM_TO_CHOOSE, StyleLine.QUIET_TIME);
    }

    @Test
    void theReasonsMatchThePlan() {
        assertThat(decide(average()).result().why()).containsExactly(WhyLine.CALM, WhyLine.TIME, WhyLine.YOUR_CHOICE);
        assertThat(decide(suitedToCalm().with(ACTIVE_DAYS, 0)).result().why())
                .containsExactly(WhyLine.PROGRAMME, WhyLine.MOVE, WhyLine.TIME, WhyLine.YOUR_CHOICE);
    }

    /** The Calm Programme has at least three sessions a week, which is more than these people have days (R23). */
    @ParameterizedTest
    @CsvSource({"1,false", "2,false", "3,true"})
    void saysThatThePlanFitsTheTimeOnlyWhenItDoes(int days, boolean fits) {
        assertThat(decide(suitedToCalm().withTime(days, 30)).result().why().contains(WhyLine.TIME)).isEqualTo(fits);
        assertThat(decide(average().withTime(days, 30)).result().why()).contains(WhyLine.TIME);
    }

    // As a whole

    @Test
    void everyNeedScoreGivesOneBand() {
        for (int stress = 0; stress <= 40; stress++) {
            for (int anxiety = 21; anxiety <= 84; anxiety++) {
                Decision decision = decide(average().with(PSS10, stress).with(STICSA_STATE, anxiety));
                assertThat(fired(decision).stream().filter(Set.of("R01", "R02", "R03")::contains)).hasSize(1);
            }
        }
    }

    @Test
    void everyFocusScoreGivesOneOrTwoAreas() {
        for (int days = 0; days <= 7; days++) {
            for (int loneliness = 3; loneliness <= 9; loneliness++) {
                for (int relations = 7; relations <= 42; relations++) {
                    assertThat(decide(average().with(ACTIVE_DAYS, days).with(LONELINESS, loneliness)
                            .with(POSITIVE_RELATIONS, relations)).result().recommended().focusAreas()).hasSizeBetween(1, 2);
                }
            }
        }
    }

    /** Every combination of the values on either side of each limit. */
    @Test
    void everyCombinationGivesACompleteAndConsistentPlan() {
        Map<List<Object>, List<StyleLine>> styles = new HashMap<>();
        int decisions = 0;
        for (Person start : List.of(average(), average().willing(true), average().willing(true).whenEverythingIsOffered())) {
            for (int[] v : combinations(new int[][] {{0, 13, 14, 26, 27, 40}, {43, 44}, {39, 40}, {9, 10, 14, 15},
                    {14, 15}, {1, 2}, {5, 6}, {21, 22}, {1, 3, 4, 7}})) {
                Person person = start.withTime(v[8], 30);
                person.scores().putAll(Map.of(PSS10, v[0], STICSA_STATE, v[1], STICSA_TRAIT, v[2], CONSCIENTIOUSNESS, v[3],
                        NEUROTICISM, v[4], ACTIVE_DAYS, v[5], LONELINESS, v[6], POSITIVE_RELATIONS, v[7]));
                Decision decision = decide(person);
                Decision.Result result = decision.result();
                List<FocusArea> areas = result.recommended().focusAreas();
                long bands = decision.rules().stream().filter(rule -> Set.of("R01", "R02", "R03").contains(rule.rule())).count();
                boolean calm = result.recommended().plan() == Plan.CALM;
                int sessions = result.sessionsPerWeek();
                boolean valid = bands == 1 && !areas.isEmpty() && areas.size() <= 2
                        && !(areas.size() == 2 && areas.contains(FocusArea.CALM))
                        && (calm ? sessions >= 3 && sessions <= 5 : sessions >= 1 && sessions <= 3 && sessions <= v[8])
                        && (!calm || result.need() == Need.ELEVATED && person.calmOffered())
                        && !result.journalling().isEmpty() && result.style().size() <= 3 && !result.why().isEmpty();
                // Need, anxiety and worry never change a "Your style" line (D-55).
                List<StyleLine> style = styles.computeIfAbsent(List.of(v[3], areas), key -> result.style());
                if (!valid || !style.equals(result.style())) {
                    throw new AssertionError("Wrong decision for " + person + ": " + result);
                }
                decisions++;
            }
        }
        assertThat(decisions).isEqualTo(3 * 6 * 2 * 2 * 4 * 2 * 2 * 2 * 2 * 4);
    }

    @Test
    void sameInputsSameDecision() {
        assertThat(decide(suitedToCalm())).isEqualTo(decide(suitedToCalm()));
    }

    @Test
    void namesWhatEachRuleLookedAt() {
        Decision decision = decide(average().with(PSS10, 20));
        assertThat(rule(decision, "R02").inputs()).containsEntry("pss10", 20).containsEntry("sticsa_state", 30);
        assertThat(fired(decision)).containsExactly("R02", "R06", "R10", "R13", "R17", "R18", "R19", "R23", "D-50");
    }

    @Test
    void refusesToGuessAMissingScoreAndDoesNotRevealTheOthers() {
        Person person = average();
        person.scores().remove(LONELINESS);
        assertThatThrownBy(() -> decide(person)).isInstanceOf(IllegalStateException.class)
                .hasMessage("The score LONELINESS is missing, so no plan can be worked out");
    }

    private static List<int[]> combinations(int[][] values) {
        List<int[]> all = List.of(new int[0]);
        for (int[] next : values) {
            all = all.stream().flatMap(start -> Arrays.stream(next).mapToObj(value -> {
                int[] longer = Arrays.copyOf(start, start.length + 1);
                longer[start.length] = value;
                return longer;
            })).toList();
        }
        return all;
    }

    private static Decision decide(Person person) {
        return RULES.decide(person.inputs());
    }

    private static Plan plan(Decision decision) {
        return decision.result().recommended().plan();
    }

    private static List<Journalling> journalling(Person person) {
        return decide(person).result().journalling();
    }

    private static List<String> fired(Decision decision) {
        return decision.rules().stream().map(FiredRule::rule).toList();
    }

    private static FiredRule rule(Decision decision, String id) {
        return decision.rules().stream().filter(rule -> rule.rule().equals(id)).findFirst().orElseThrow();
    }
}
