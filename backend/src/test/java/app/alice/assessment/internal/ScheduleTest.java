package app.alice.assessment.internal;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import app.alice.assessment.Assessments.Occasion;
import app.alice.assessment.internal.Schedule.Completion;
import app.alice.assessment.internal.Schedule.Due;
import app.alice.assessment.internal.Schedule.Progress;
import app.alice.assessment.internal.Schedule.Step;
import app.alice.config.Release;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class ScheduleTest {

    private static final LocalDate START = LocalDate.of(2026, 3, 1);
    private static final Progress NEW = new Progress(null, null);
    private static final List<String> WEEK_4 = List.of("active_days", "fitness", "loneliness", "pss10", "sticsa_state");

    private final Schedule firstRelease = new Schedule(RealConfig.SETTINGS, new Release.Offered(false, false, false));

    @Test
    void onboardingAsksEverythingOfTheFirstReleaseInOrder() {
        Due due = firstRelease.due(NEW, Map.of(), START).orElseThrow();

        assertThat(due.occasion()).isEqualTo(Occasion.ONBOARDING);
        assertThat(open(due)).containsExactly("active_days", "fitness", "loneliness", "pss10", "sticsa_state",
                "sticsa_trait", "mini_ipip", "ryff42", "safety_question");
    }

    @ParameterizedTest
    @CsvSource(nullValues = "none", textBlock = """
            false, false, false, none
            true,  false, false, vviq
            false, true,  false, life_areas
            false, false, true,  life_areas vviq mcoi
            true,  true,  true,  life_areas vviq mcoi
            """)
    void asksMoreOnlyWhenTheReleaseOffersIt(boolean calm, boolean addOns, boolean fullProfile, String extra) {
        Schedule schedule = new Schedule(RealConfig.SETTINGS, new Release.Offered(calm, addOns, fullProfile));
        List<String> expected = extra == null ? List.of() : List.of(extra.split(" "));

        assertThat(open(schedule.due(NEW, Map.of(), START).orElseThrow()))
                .filteredOn(id -> List.of("life_areas", "vviq", "mcoi").contains(id)).isEqualTo(expected);
        assertThat(List.of("life_areas", "vviq", "mcoi")).filteredOn(schedule::everAsks).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "sticsa_state, 7, false", "sticsa_state, 8, true",
            "safety_question, 7, false", "safety_question, 8, true",
            "pss10, 27, false", "pss10, 28, true",
            "sticsa_trait, 200, false", "ryff42, 200, false"})
    void aSlowOnboardingAsksAgainOnlyWhatIsTooOld(String id, int daysLater, boolean askedAgain) {
        Due due = firstRelease.due(NEW, Map.of(id, new Completion(0, START)), START.plusDays(daysLater)).orElseThrow();

        assertThat(due.asks(id)).isEqualTo(askedAgain);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "none", textBlock = """
            0,   none
            27,  none
            28,  WEEK_4
            55,  WEEK_4
            56,  WEEK_8
            83,  WEEK_8
            84,  MONTHLY
            112, MONTHLY
            -1,  none
            """)
    void theClockOpensOneOccasionAfterAnother(int day, Occasion expected) {
        assertThat(firstRelease.due(new Progress(START, 0), onboardedOn(START), START.plusDays(day)).map(Due::occasion).orElse(null))
                .isEqualTo(expected);
    }

    @Test
    void eachOccasionAsksItsOwnSet() {
        Progress onboarded = new Progress(START, 0);
        List<String> week8 = new ArrayList<>(WEEK_4);
        week8.add("ryff42");

        assertThat(open(firstRelease.due(onboarded, onboardedOn(START), START.plusDays(28)).orElseThrow())).isEqualTo(WEEK_4);
        assertThat(open(firstRelease.due(onboarded, onboardedOn(START), START.plusDays(56)).orElseThrow())).isEqualTo(week8);
        assertThat(open(firstRelease.due(onboarded, onboardedOn(START), START.plusDays(84)).orElseThrow())).containsExactly("pss10");
    }

    /** They joined before the release that needs these questions, so the next occasion asks them, once (D-43). */
    @ParameterizedTest
    @CsvSource({"28, 1", "56, 2", "84, 3", "140, 5"})
    void whoeverJoinedBeforeTheCalmProgrammeIsAskedItsQuestionsOnce(int day, int number) {
        Schedule schedule = new Schedule(RealConfig.SETTINGS, new Release.Offered(true, true, false));
        Progress progress = new Progress(START, number - 1);
        Map<String, Completion> latest = onboardedOn(START);
        latest.keySet().removeAll(List.of("vviq", "life_areas", "mcoi"));

        Due due = schedule.due(progress, latest, START.plusDays(day)).orElseThrow();
        assertThat(open(due)).endsWith("life_areas", "vviq");

        latest.put("vviq", new Completion(number, START.plusDays(day)));
        latest.put("life_areas", new Completion(number, START.plusDays(day)));
        assertThat(schedule.occasion(number, latest, START.plusDays(day)).asks("vviq")).isFalse();
        assertThat(schedule.occasion(number + 1, latest, START.plusDays(day + 28)).steps()).extracting(Step::questionnaire)
                .doesNotContain("vviq");
        assertThat(schedule.occasion(3, latest, START.plusDays(day + 28)).asks("life_areas")).isEqualTo(false);
    }

    @Test
    void aFinishedOccasionStaysClosedUntilTheNextOne() {
        Map<String, Completion> latest = onboardedOn(START);
        WEEK_4.forEach(id -> latest.put(id, new Completion(1, START.plusDays(28))));
        Progress week4Done = new Progress(START, 1);

        assertThat(firstRelease.due(week4Done, latest, START.plusDays(55))).isEmpty();
        assertThat(firstRelease.due(week4Done, latest, START.plusDays(56)).map(Due::occasion)).contains(Occasion.WEEK_8);
    }

    @Test
    void aLateReassessmentIsNotFollowedByAnotherPss10TooSoon() {
        Map<String, Completion> latest = onboardedOn(START);
        WEEK_4.forEach(id -> latest.put(id, new Completion(1, START.plusDays(50))));

        Due week8 = firstRelease.due(new Progress(START, 1), latest, START.plusDays(56)).orElseThrow();
        assertThat(open(week8)).containsExactly("active_days", "fitness", "loneliness", "sticsa_state", "ryff42");
        assertThat(firstRelease.due(new Progress(START, 2), latest, START.plusDays(83))).isEmpty();
        assertThat(open(firstRelease.due(new Progress(START, 2), latest, START.plusDays(84)).orElseThrow())).containsExactly("pss10");
    }

    /** Someone who answers whatever is due, but a different number of days late each time, over two years. */
    @Test
    void thePss10IsNeverAskedTwiceWithin28DaysAndNeverForgotten() {
        for (int late = 0; late < 28; late++) {
            Map<String, Completion> latest = onboardedOn(START);
            Progress progress = new Progress(START, 0);
            LocalDate lastPss10 = START;
            LocalDate dueSince = null;
            for (LocalDate today = START; today.isBefore(START.plusYears(2)); today = today.plusDays(1)) {
                Due due = firstRelease.due(progress, latest, today).orElse(null);
                dueSince = due == null ? null : dueSince == null ? today : dueSince;
                if (due == null || today.isBefore(dueSince.plusDays((late * 7L + due.number()) % 28))) {
                    assertThat(today).as("a PSS-10 is due at least every 8 weeks").isBeforeOrEqualTo(lastPss10.plusDays(83));
                    continue;
                }
                if (due.asks("pss10")) {
                    assertThat(today).isAfterOrEqualTo(lastPss10.plusDays(28));
                    lastPss10 = today;
                }
                for (String id : open(due)) {
                    latest.put(id, new Completion(due.number(), today));
                }
                progress = new Progress(START, due.number());
                dueSince = null;
            }
        }
    }

    private static List<String> open(Due due) {
        return due.steps().stream().filter(step -> !step.done()).map(Step::questionnaire).toList();
    }

    private static Map<String, Completion> onboardedOn(LocalDate day) {
        Map<String, Completion> latest = new HashMap<>();
        RealConfig.SETTINGS.occasions().get(Occasion.ONBOARDING).forEach(entry -> latest.put(entry.id(), new Completion(0, day)));
        return latest;
    }
}
