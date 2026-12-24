package app.alice.plan.internal;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import app.alice.allocation.Allocation;
import app.alice.allocation.Allocation.Breathing;
import app.alice.allocation.Allocation.Journalling;
import app.alice.checkin.Checkins.Checkin;
import app.alice.plan.Activity;
import app.alice.plan.Activity.Version;
import app.alice.plan.internal.PlanStore.DoneOn;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static app.alice.allocation.Allocation.FocusArea.CALM;
import static app.alice.plan.internal.TestPlan.CATALOGUE;
import static app.alice.plan.internal.TestPlan.CONFIG;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Scores, stress, week dates and versions, at and around every threshold. */
class PlanRulesTest {

    @Test
    void theScoreStartsFromTwoNeutralRatings() {
        assertThat(score(List.of(), List.of(), false)).isEqualTo(3);
        assertThat(score(List.of(), List.of(), true)).isEqualTo(3.5);
        assertThat(score(List.of(5), List.of(), false)).isCloseTo(11 / 3.0, within(1e-9));
        assertThat(score(List.of(2, 2), List.of(), false)).isEqualTo(2.5);
    }

    @Test
    void stressCountsOnlyAfterThreeCompletionsAndOnlyUpToHalfAPoint() {
        assertThat(score(List.of(), List.of(-1, 0), false)).isEqualTo(3);
        assertThat(score(List.of(), List.of(-1, 0, 0), false)).isCloseTo(3 + 1 / 3.0, within(1e-9));
        assertThat(score(List.of(), List.of(1, 0, 0), false)).isCloseTo(3 - 1 / 3.0, within(1e-9));
        assertThat(score(List.of(), List.of(-5, -5, -5), false)).isEqualTo(3.5);
        assertThat(score(List.of(), List.of(5, 5, 5), false)).isEqualTo(2.5);
    }

    @Test
    void theChangeInStressNeedsACheckinOnBothDays() {
        List<Checkin> checkins = List.of(checkin("2026-01-09", 2), checkin("2026-01-07", 3), checkin("2026-01-06", 7), checkin("2026-01-05", 5));

        assertThat(StressHistory.changesAfter(List.of(done("CAL-01", "2026-01-05"), done("CAL-01", "2026-01-06"), done("CAL-01", "2026-01-07"),
                done("CAL-02", "2026-01-09")), checkins)).isEqualTo(Map.of("CAL-01", List.of(2, -4)));
    }

    @ParameterizedTest
    @CsvSource({
            "2026-01-05, 2026-01-11", // Monday
            "2026-01-08, 2026-01-11", // Thursday, four days left
            "2026-01-09, 2026-01-18", // Friday, three days left
            "2026-01-11, 2026-01-18", // Sunday
            "2026-03-29, 2026-04-05", // Sunday on which the clocks go forward
    })
    void theFirstWeekStartsOnAcceptanceAndEndsOnASunday(LocalDate acceptedOn, LocalDate end) {
        for (LocalDate today = acceptedOn; !today.isAfter(end); today = today.plusDays(1)) {
            assertThat(WeekDates.current(today, acceptedOn, null, 4)).isEqualTo(new WeekDates(acceptedOn, end));
        }
        assertThat(WeekDates.current(end.plusDays(1), acceptedOn, end, 4)).isEqualTo(new WeekDates(end.plusDays(1), end.plusDays(7)));
    }

    @Test
    void weeksAwayAreSkippedAndANewStartCountsAsAFirstWeek() {
        LocalDate lastEnd = LocalDate.parse("2026-01-11");
        LocalDate saturday = LocalDate.parse("2026-02-07");

        assertThat(WeekDates.current(saturday, LocalDate.parse("2026-01-05"), lastEnd, 4))
                .isEqualTo(new WeekDates(LocalDate.parse("2026-02-02"), LocalDate.parse("2026-02-08")));
        assertThat(WeekDates.current(saturday, saturday, lastEnd, 4)).isEqualTo(new WeekDates(saturday, LocalDate.parse("2026-02-15")));
    }

    @ParameterizedTest
    @CsvSource({"15,10", "19,10", "20,20", "29,20", "30,30", "120,30"})
    void theLongestVersionThatFitsIsChosenFromTwentyMinutesUp(int minutesPerDay, int expected) {
        assertThat(version("CAL-06", minutesPerDay, false).minutes()).isEqualTo(expected);
    }

    @Test
    void higherTraitAnxietyGivesTheShortBreathingMeditationWithEyesOpen() {
        assertThat(version("CAL-01", 60, false)).returns(20, Version::minutes).returns(false, Version::eyesOpen);
        assertThat(version("CAL-01", 60, true)).returns(10, Version::minutes).returns(true, Version::eyesOpen);
        assertThat(version("CAL-07", 60, true).minutes()).isEqualTo(20);
    }

    @Test
    void imageryAndChairVersionsGoOnlyToThoseTheyAreFor() {
        Activity activity = new Activity("CAL-99", "Name", "Description", List.of(Activity.Pillar.CALM), Activity.Kind.GUIDED, Set.of(), Set.of(),
                List.of(version("chair", false, true), version("standing", false, false), version("picture", true, false)), List.of("E25"),
                Activity.Status.DRAFT);

        assertThat(VersionChoice.choose(activity, allocation(false, false, false), 60, CONFIG.length()).id()).isEqualTo("standing");
        assertThat(VersionChoice.choose(activity, allocation(false, false, true), 60, CONFIG.length()).id()).isEqualTo("chair");
        assertThat(VersionChoice.choose(activity, allocation(false, true, false), 60, CONFIG.length()).id()).isEqualTo("picture");
    }

    private static Version version(String id, boolean imagery, boolean chair) {
        return new Version(id, 15, true, imagery, chair, List.of("Step"), List.of(), List.of(), null);
    }

    private static Version version(String activityId, int minutesPerDay, boolean shorter) {
        return VersionChoice.choose(CATALOGUE.get(activityId), allocation(shorter, false, false), minutesPerDay, CONFIG.length());
    }

    private static Allocation allocation(boolean shorter, boolean imagery, boolean chair) {
        Instant now = Instant.parse("2026-01-05T09:00:00Z");
        return new Allocation(new UUID(0, 1), Allocation.Need.LOW, Allocation.Plan.FLEXIBLE, Allocation.Pace.STANDARD, List.of(CALM),
                Breathing.BOX, List.of(Journalling.GRATITUDE), shorter, imagery, chair, Set.of(), List.of(), 3, 30, "test", now, now);
    }

    private static double score(List<Integer> ratings, List<Integer> stressChanges, boolean recommended) {
        return new Experience(ratings, stressChanges, 1, null).score(CONFIG.learning(), recommended);
    }

    private static Checkin checkin(String date, int stress) {
        return new Checkin(LocalDate.parse(date), stress, 5);
    }

    private static DoneOn done(String activityId, String date) {
        return new DoneOn(activityId, LocalDate.parse(date));
    }
}
