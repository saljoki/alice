package app.alice.plan.internal;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import app.alice.allocation.Allocation;
import app.alice.allocation.Allocation.Breathing;
import app.alice.allocation.Allocation.Condition;
import app.alice.allocation.Allocation.FocusArea;
import app.alice.allocation.Allocation.Journalling;
import app.alice.plan.Activity;
import app.alice.plan.Activity.Pillar;
import app.alice.plan.internal.WeekGenerator.Choice;
import app.alice.plan.internal.WeekGenerator.Input;
import app.alice.plan.internal.WeekGenerator.Reason;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import static app.alice.allocation.Allocation.FocusArea.CALM;
import static app.alice.allocation.Allocation.FocusArea.CONNECT;
import static app.alice.allocation.Allocation.FocusArea.MOVE;
import static app.alice.plan.internal.TestPlan.GENERATOR;
import static app.alice.plan.internal.TestPlan.flexible;
import static org.assertj.core.api.Assertions.assertThat;

class WeekGeneratorTest {

    private static final ToIntFunction<String> LIKES_ALL = id -> 4;

    static Stream<List<FocusArea>> everyFocus() {
        return Stream.of(List.of(MOVE), List.of(CONNECT), List.of(CALM), List.of(MOVE, CONNECT), List.of(MOVE, CALM), List.of(CONNECT, CALM));
    }

    @ParameterizedTest
    @MethodSource("everyFocus")
    void everyWeekIsFullAndFitsTheUsersTime(List<FocusArea> focus) {
        Allocation allocation = flexible(focus.toArray(FocusArea[]::new));
        for (int days = 1; days <= 7; days++) {
            for (int minutes = 15; minutes <= 120; minutes += 15) {
                List<List<Choice>> weeks = simulate(allocation, days, minutes, 8, LIKES_ALL);

                for (List<Choice> week : weeks) {
                    int mostMinutes = minutes;
                    assertThat(week).hasSize(Math.min(3, days));
                    assertThat(ids(week)).doesNotHaveDuplicates();
                    assertThat(week).allSatisfy(choice -> {
                        assertThat(choice.activity().versions()).contains(choice.version());
                        assertThat(choice.version().minutes()).isLessThanOrEqualTo(mostMinutes);
                        assertThat(choice.version().imagery()).isFalse();
                        assertThat(choice.activity().pillars()).contains(choice.pillar());
                    });
                }
                assertThat(simulate(allocation, days, minutes, 8, LIKES_ALL)).isEqualTo(weeks);
            }
        }
    }

    @ParameterizedTest
    @MethodSource("everyFocus")
    void aWeekWithTwoOrMoreSlotsServesEveryFocusArea(List<FocusArea> focus) {
        for (int days = 2; days <= 7; days++) {
            for (List<Choice> week : simulate(flexible(focus.toArray(FocusArea[]::new)), days, 30, 8, LIKES_ALL)) {
                assertThat(week.stream().map(choice -> choice.pillar().name()).collect(Collectors.toSet()))
                        .containsAll(focus.stream().map(FocusArea::name).toList());
            }
        }
    }

    @Test
    void slotsFollowTheOrderForTheFocusArea() {
        assertThat(pillars(flexible(MOVE))).containsExactly(Pillar.MOVE, Pillar.CALM, Pillar.MOVE);
        assertThat(pillars(flexible(CONNECT))).containsExactly(Pillar.CONNECT, Pillar.CALM, Pillar.MOVE);
        assertThat(pillars(flexible(CALM))).containsExactly(Pillar.CALM, Pillar.MOVE, Pillar.CALM);
        assertThat(pillars(flexible(MOVE, CONNECT))).containsExactly(Pillar.MOVE, Pillar.CONNECT, Pillar.CALM);
        assertThat(ids(firstWeek(flexible(CONNECT))).get(2)).isEqualTo("MOV-05");
        assertThat(ids(firstWeek(flexible(CALM))).get(1)).isEqualTo("MOV-05");
    }

    @Test
    void twoFocusAreasTakeTurnsWhenThereIsOneSlot() {
        assertThat(simulate(flexible(MOVE, CONNECT), 1, 30, 4, LIKES_ALL)).extracting(week -> week.getFirst().pillar())
                .containsExactly(Pillar.MOVE, Pillar.CONNECT, Pillar.MOVE, Pillar.CONNECT);
    }

    @Test
    void lastWeeksActivitiesOnlyComeBackWhenThePillarHasNothingElse() {
        List<List<String>> weeks = simulate(flexible(CALM), 3, 30, 8, LIKES_ALL).stream().map(WeekGeneratorTest::ids).toList();
        for (int i = 1; i < weeks.size(); i++) {
            Set<String> repeated = new HashSet<>(weeks.get(i));
            repeated.retainAll(weeks.get(i - 1));
            assertThat(repeated).containsExactly("MOV-05");
        }
        assertThat(simulate(flexible(CONNECT), 1, 30, 3, LIKES_ALL)).extracting(week -> ids(week).getFirst()).containsOnly("CAL-02");
    }

    @Test
    void everythingIsTriedBeforeAnythingIsRepeatedByChoice() {
        Set<String> firstThreeWeeks = simulate(flexible(CALM), 3, 30, 3, LIKES_ALL).stream().flatMap(week -> ids(week).stream())
                .collect(Collectors.toSet());

        assertThat(firstThreeWeeks).containsExactlyInAnyOrder("MOV-05", "CAL-01", "CAL-02", "CAL-05", "CAL-06", "CAL-07", "CAL-11");
    }

    @Test
    void onlyOneTypeOfBreathingAndOfJournallingIsPlanned() {
        for (Breathing breathing : Breathing.values()) {
            for (Journalling journalling : Journalling.values()) {
                Set<String> planned = simulate(with(breathing, List.of(journalling), Set.of(), CALM), 3, 30, 8, LIKES_ALL).stream()
                        .flatMap(week -> ids(week).stream()).collect(Collectors.toSet());

                assertThat(planned).containsOnlyOnceElementsOf(List.of(TestPlan.CONFIG.breathing().get(breathing),
                        TestPlan.CONFIG.journalling().get(journalling))).hasSize(7);
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"MOV-05", "CAL-06"})
    void aDislikedMoveActivityBecomesRareAndDropsOut(String disliked) {
        long whenLiked = count(disliked, simulate(flexible(MOVE), 3, 30, 12, LIKES_ALL));
        List<List<Choice>> weeks = simulate(flexible(MOVE), 3, 30, 12, id -> id.equals(disliked) ? 2 : 4);

        // 2.67, then exactly 2.5, then 2.4
        assertThat(count(disliked, weeks)).isEqualTo(3).isLessThan(whenLiked);
        assertThat(weeks.getLast()).hasSize(3).extracting(Choice::reason).contains(Reason.CALM_INSTEAD);
    }

    @Test
    void anActivityDropsOutEvenWhenItIsTheOnlyOneInItsPillar() {
        List<List<Choice>> weeks = simulate(flexible(CONNECT), 3, 30, 8, id -> id.equals("CAL-02") ? 1 : 4);

        assertThat(count("CAL-02", weeks)).isEqualTo(1);
        assertThat(weeks.get(1).getFirst().pillar()).isEqualTo(Pillar.CALM);
    }

    @ParameterizedTest
    @MethodSource("everyFocus")
    void aUserWhoDislikesEverythingStillGetsAFullWeek(List<FocusArea> focus) {
        assertThat(simulate(flexible(focus.toArray(FocusArea[]::new)), 7, 15, 12, id -> 1))
                .allSatisfy(week -> assertThat(ids(week)).hasSize(3).doesNotHaveDuplicates());
    }

    @Test
    void recommendedActivitiesComeFirstAmongTheNewOnes() {
        assertThat(ids(firstWeek(flexible(CALM))).getFirst()).isEqualTo("CAL-01");
        assertThat(ids(firstWeek(with(Breathing.BOX, List.of(Journalling.BRIEF_PROMPTED), Set.of(Condition.HIGHER_ANXIETY), CALM))).getFirst())
                .isEqualTo("CAL-03");
    }

    @Test
    void theTypeOfJournallingThatTheProfilePointsToCountsAsRecommended() {
        for (Journalling type : List.of(Journalling.EXPRESSIVE, Journalling.GRATITUDE, Journalling.BEST_POSSIBLE_SELF)) {
            assertThat(firstWeek(with(Breathing.BOX, List.of(type), Set.of(), CALM)).getFirst())
                    .returns(TestPlan.CONFIG.journalling().get(type), choice -> choice.activity().id())
                    .returns(3.5, Choice::score);
        }
        // Also the fallback when nothing points to a type (R17)
        assertThat(ids(firstWeek(with(Breathing.BOX, List.of(Journalling.BRIEF_PROMPTED), Set.of(), CALM))).getFirst()).isEqualTo("CAL-01");
    }

    @Test
    void highDailyStressCountsAsARecommendation() {
        Allocation stressed = with(Breathing.CYCLIC_SIGHING, List.of(Journalling.BRIEF_PROMPTED), Set.of(Condition.HIGH_DAILY_STRESS), CALM);

        assertThat(ids(firstWeek(stressed))).containsExactly("CAL-05", "MOV-05", "CAL-07");
    }

    @Test
    void gratitudeCountsAsConnectOnlyForPeopleWithLowPositiveRelations() {
        List<Journalling> gratitude = List.of(Journalling.GRATITUDE);

        assertThat(simulate(with(Breathing.BOX, gratitude, Set.of(Condition.LOW_POSITIVE_RELATIONS), CONNECT), 1, 30, 4, LIKES_ALL))
                .extracting(week -> ids(week).getFirst()).containsExactly("CAL-02", "CAL-09", "CAL-02", "CAL-09");
        assertThat(simulate(with(Breathing.BOX, gratitude, Set.of(Condition.LOW_SELF_ACCEPTANCE), CONNECT), 1, 30, 4, LIKES_ALL))
                .extracting(week -> ids(week).getFirst()).containsOnly("CAL-02");
    }

    /** The catalogue recommends CAL-11 for low Conscientiousness or low Openness. As the fallback it isn't recommended. */
    @ParameterizedTest
    @EnumSource(value = Condition.class, names = {"LOW_CONSCIENTIOUSNESS", "LOW_OPENNESS"})
    void briefPromptsComeFirstForThePeopleTheySuit(Condition condition) {
        List<Journalling> brief = List.of(Journalling.BRIEF_PROMPTED);

        assertThat(ids(firstWeek(with(Breathing.CYCLIC_SIGHING, brief, Set.of(condition), CALM)))).first().isEqualTo("CAL-11");
        assertThat(ids(firstWeek(with(Breathing.CYCLIC_SIGHING, brief, Set.of(), CALM)))).doesNotContain("CAL-11");
    }

    @Test
    void whenSeveralTypesOfJournallingSuitTheUserTheirOwnChoiceDecides() {
        Allocation tie = with(Breathing.BOX, List.of(Journalling.EXPRESSIVE, Journalling.BEST_POSSIBLE_SELF), Set.of(), CALM);
        Map<String, Experience> none = Map.of();
        Map<String, Experience> swapped = Map.of("CAL-10", new Experience(List.of(), List.of(), 1, 1));

        assertThat(alternatives(tie, none, Pillar.CALM, "CAL-01", "MOV-05")).contains("CAL-08", "CAL-10").doesNotContain("CAL-09", "CAL-11");
        assertThat(alternatives(tie, none, Pillar.CALM, "CAL-08", "MOV-05")).contains("CAL-10");
        assertThat(alternatives(tie, none, Pillar.CALM, "CAL-01", "CAL-08")).doesNotContain("CAL-10");
        assertThat(everPlanned(tie, none)).contains("CAL-08").doesNotContain("CAL-10");
        assertThat(everPlanned(tie, swapped)).contains("CAL-10").doesNotContain("CAL-08");
    }

    @Test
    void alternativesComeFromTheSamePillarUnlessThatLeavesFewerThanTwo() {
        assertThat(alternatives(flexible(CALM), Map.of(), Pillar.CALM, "CAL-01", "MOV-05", "CAL-02"))
                .containsExactly("CAL-03", "CAL-04", "CAL-05", "CAL-06", "CAL-07", "CAL-11");
        assertThat(alternatives(flexible(MOVE), Map.of(), Pillar.MOVE, "MOV-05", "CAL-01"))
                .startsWith("CAL-06").contains("CAL-02", "CAL-07").doesNotContain("MOV-05", "CAL-01");
    }

    @Test
    void anActivityThatDroppedOutCanStillBeSwappedBackIn() {
        Map<String, Experience> disliked = Map.of("CAL-07", new Experience(List.of(1, 1, 1), List.of(), 3, null));

        assertThat(alternatives(flexible(CALM), disliked, Pillar.CALM, "CAL-01")).endsWith("CAL-07");
        Choice swap = GENERATOR.swapTo(TestPlan.CATALOGUE.get("CAL-07"), Pillar.CALM, new Input(flexible(CALM), 3, 30, 4, disliked, Set.of()));
        assertThat(swap.reason()).isEqualTo(Reason.CHOSEN_BY_USER);
        assertThat(swap.version().minutes()).isEqualTo(20);
    }

    @Test
    void planningAgainKeepsWhatIsDoneAndFillsTheRestForTheNewFocus() {
        Input move = new Input(flexible(MOVE), 3, 30, 1, Map.of(), Set.of());

        assertThat(ids(GENERATOR.generate(move, Set.of("CAL-01")))).containsExactlyInAnyOrder("MOV-05", "CAL-06");
        assertThat(GENERATOR.generate(move, List.of("MOV-05"))).extracting(Choice::pillar).containsExactly(Pillar.CALM, Pillar.MOVE);
        assertThat(GENERATOR.generate(move, List.of("CAL-01", "CAL-02", "CAL-07"))).isEmpty();
    }

    @Test
    void theReasonSaysWhichRuleDecided() {
        assertThat(firstWeek(flexible(CONNECT))).extracting(Choice::reason)
                .containsExactly(Reason.ONLY_OPTION, Reason.NOT_TRIED_YET, Reason.ONLY_OPTION);
        assertThat(simulate(flexible(CALM), 3, 30, 5, LIKES_ALL).getLast().getFirst().reason()).isEqualTo(Reason.HIGHEST_SCORE);
    }

    /** Plays a user who does and rates everything in the plan. */
    static List<List<Choice>> simulate(Allocation allocation, int days, int minutes, int weeks, ToIntFunction<String> rating) {
        Map<String, Experience> experience = new HashMap<>();
        Set<String> lastWeek = Set.of();
        List<List<Choice>> plan = new ArrayList<>();
        for (int number = 1; number <= weeks; number++) {
            List<Choice> week = GENERATOR.generate(new Input(allocation, days, minutes, number, Map.copyOf(experience), lastWeek), Set.of());
            for (String id : ids(week)) {
                List<Integer> ratings = new ArrayList<>(experience.getOrDefault(id, Experience.NONE).ratings());
                ratings.add(rating.applyAsInt(id));
                experience.put(id, new Experience(ratings, List.of(), number, null));
            }
            lastWeek = Set.copyOf(ids(week));
            plan.add(week);
        }
        return plan;
    }

    private static List<Choice> firstWeek(Allocation allocation) {
        return simulate(allocation, 3, 30, 1, LIKES_ALL).getFirst();
    }

    private static List<Pillar> pillars(Allocation allocation) {
        return firstWeek(allocation).stream().map(Choice::pillar).toList();
    }

    private static List<String> ids(List<Choice> week) {
        return week.stream().map(choice -> choice.activity().id()).toList();
    }

    private static long count(String id, List<List<Choice>> weeks) {
        return weeks.stream().filter(week -> ids(week).contains(id)).count();
    }

    private static Set<String> everPlanned(Allocation allocation, Map<String, Experience> experience) {
        Set<String> planned = new HashSet<>();
        IntStream.range(0, 4).forEach(week -> planned.addAll(ids(GENERATOR.generate(
                new Input(allocation, 3, 30, 2, experience, Set.copyOf(planned)), Set.of()))));
        return planned;
    }

    private static List<String> alternatives(Allocation allocation, Map<String, Experience> experience, Pillar pillar, String current,
            String... others) {
        return GENERATOR.alternatives(new Input(allocation, 3, 30, 4, experience, Set.of()), pillar, current, List.of(others))
                .stream().map(Activity::id).toList();
    }

    private static Allocation with(Breathing breathing, List<Journalling> journalling, Set<Condition> conditions, FocusArea... focus) {
        return TestPlan.allocation(Allocation.Plan.FLEXIBLE, List.of(focus), breathing, journalling, false, conditions,
                Instant.parse("2026-01-05T09:00:00Z"));
    }
}
