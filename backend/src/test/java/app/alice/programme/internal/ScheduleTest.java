package app.alice.programme.internal;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;

import app.alice.allocation.Allocation.LifeArea;
import app.alice.programme.internal.Programme.Week;
import app.alice.programme.internal.Schedule.SessionState;
import app.alice.programme.internal.Schedule.State;
import app.alice.programme.internal.Schedule.WeekState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static app.alice.programme.internal.Schedule.State.DONE;
import static app.alice.programme.internal.Schedule.State.LOCKED;
import static app.alice.programme.internal.Schedule.State.OPEN;
import static org.assertj.core.api.Assertions.assertThat;

class ScheduleTest {

    private static final LocalDate START = LocalDate.of(2026, 1, 7);

    private final ProgrammeFiles files = new ProgrammeFiles(TestCatalogue.configFiles());
    private final List<Week> calm = files.calm().weeks();
    private final Map<String, LocalDate> done = new HashMap<>();

    @Test
    void theFirstSessionIsOpenOnTheFirstDayAndTheRestWaits() {
        Schedule schedule = on(0);

        assertThat(states(schedule, 1)).containsExactly(OPEN, LOCKED, LOCKED, LOCKED, LOCKED);
        assertThat(schedule.weeks().getFirst().opensOn()).isEqualTo(START);
        assertThat(schedule.weeks().get(1).state()).isEqualTo(LOCKED);
        assertThat(schedule.weeks().get(1).opensOn()).as("depends on sessions still to be done").isNull();
    }

    @Test
    void coreSessionsOpenInOrderAndOptionalOnesAfterThem() {
        done("CP-W1-S1", 0);
        assertThat(states(on(0), 1)).containsExactly(DONE, OPEN, LOCKED, LOCKED, LOCKED);
        done("CP-W1-S2", 0);
        done("CP-W1-S3", 0);
        assertThat(states(on(0), 1)).containsExactly(DONE, DONE, DONE, OPEN, OPEN);
        done("CP-W1-S5", 0);
        assertThat(states(on(0), 1)).containsExactly(DONE, DONE, DONE, OPEN, DONE);
    }

    @Test
    void theNextWeekOpensAfterSevenDaysWhenTheCoreSessionsAreDone() {
        week1CoresDone(2);

        assertThat(on(6).weeks().get(1).state()).isEqualTo(LOCKED);
        assertThat(on(6).weeks().get(1).opensOn()).isEqualTo(START.plusDays(7));
        assertThat(on(6).currentWeek()).isEqualTo(1);
        assertThat(on(7).weeks().get(1).state()).isEqualTo(OPEN);
        assertThat(on(7).currentWeek()).isEqualTo(2);
    }

    @Test
    void sevenDaysAloneOpenNothing() {
        done("CP-W1-S1", 0);
        done("CP-W1-S2", 1);
        done("CP-W1-S4", 1);

        assertThat(on(60).currentWeek()).isEqualTo(1);
        assertThat(states(on(60), 1)).containsExactly(DONE, DONE, OPEN, DONE, LOCKED);
    }

    @Test
    void afterMissedWeeksTheNextOneOpensOnTheDayOfTheLastCoreSessionAndTakesItsOwnSevenDays() {
        done("CP-W1-S1", 0);
        done("CP-W1-S2", 1);
        done("CP-W1-S3", 23);
        assertThat(on(23).weeks().get(1).opensOn()).isEqualTo(START.plusDays(23));
        assertThat(on(23).weeks().get(1).state()).isEqualTo(OPEN);

        List.of("CP-W2-S1", "CP-W2-S2", "CP-W2-S3").forEach(id -> done(id, 24));
        assertThat(on(29).currentWeek()).isEqualTo(2);
        assertThat(on(30).currentWeek()).isEqualTo(3);
    }

    @Test
    void optionalSessionsOfEarlierWeeksStayOpen() {
        week1CoresDone(2);

        assertThat(states(on(20), 1)).containsExactly(DONE, DONE, DONE, OPEN, OPEN);
        assertThat(on(20).weeks().getFirst().state()).isEqualTo(DONE);
    }

    @Test
    void nothingIsOpenWhilePausedAndNothingIsLost() {
        week1CoresDone(2);

        Schedule paused = Schedule.of(calm, START, done, START.plusDays(10), false);

        assertThat(states(paused, 1)).containsExactly(DONE, DONE, DONE, LOCKED, LOCKED);
        assertThat(states(paused, 2)).containsOnly(LOCKED);
        assertThat(paused.currentWeek()).isEqualTo(2);
        assertThat(states(on(10), 2)).startsWith(OPEN);
    }

    @Test
    void travellingWestDoesNotLockAWeekThatAlreadyBegan() {
        week1CoresDone(2);
        done("CP-W2-S1", 7);

        assertThat(on(6).weeks().get(1).state()).isEqualTo(OPEN);
        assertThat(states(on(6), 2)).startsWith(DONE, OPEN);
    }

    @Test
    void travellingWestRightAfterTheStartDoesNotLockTheFirstWeek() {
        Schedule schedule = on(-1);

        assertThat(states(schedule, 1)).startsWith(OPEN);
        assertThat(schedule.weeks().getFirst().opensOn()).isEqualTo(START.minusDays(1));
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 4, 5})
    void someoneWhoNeverMissesTakesExactlyEightWeeks(int perWeek) {
        int lastDay = simulate(calm, day -> day % 7 < perWeek ? 1 : 0);

        assertThat(lastDay).isEqualTo(7 * 7 + 2);
        assertThat(done).hasSizeGreaterThanOrEqualTo(8 * perWeek - (perWeek - 3));
    }

    /** Away in calendar weeks 3 and 6. Someone who does more than the core sessions can catch up part of the time. */
    @ParameterizedTest
    @CsvSource({"3, 65", "4, 58", "5, 53"})
    void missedWeeksRollForward(int perWeek, int expectedLastDay) {
        int lastDay = simulate(calm, day -> day / 7 == 2 || day / 7 == 5 ? 0 : day % 7 < perWeek ? 1 : 0);

        assertThat(lastDay).isEqualTo(expectedLastDay);
        List<LocalDate> opened = on(lastDay).weeks().stream().map(WeekState::opensOn).toList();
        for (int week = 1; week < opened.size(); week++) {
            assertThat(opened.get(week)).isAfterOrEqualTo(opened.get(week - 1).plusDays(7));
        }
    }

    @Test
    void doingEverythingInOneGoStillTakesSevenWeeksToReachTheEnd() {
        assertThat(simulate(calm, day -> 40)).isEqualTo(7 * 7);
        assertThat(done).hasSize(40);
    }

    @Test
    void addOnsTakeFourWeeksAtTheStandardPaceAndEightAtTheGentlerOne() {
        for (LifeArea area : LifeArea.values()) {
            Programme addOn = files.addOn(area);
            assertThat(addOn.weeksAt(2)).hasSize(4).allMatch(week -> week.sessions().size() == 2);
            assertThat(addOn.weeksAt(1)).hasSize(8).allMatch(week -> week.sessions().size() == 1);

            done.clear();
            assertThat(simulate(addOn.weeksAt(2), day -> 1)).isEqualTo(3 * 7 + 1);
            done.clear();
            assertThat(simulate(addOn.weeksAt(1), day -> 1)).isEqualTo(7 * 7);
        }
    }

    @Test
    void anAddOnKeepsItsProgressWhenThePaceChanges() {
        Programme addOn = files.addOn(LifeArea.WORK);
        done("AO-J-W1-S1", 0);
        done("AO-W1-S2", 3);

        Schedule gentler = Schedule.of(addOn.weeksAt(1), START, done, START.plusDays(9), true);
        assertThat(gentler.weeks().subList(0, 3)).extracting(WeekState::state).containsExactly(DONE, DONE, LOCKED);
        assertThat(gentler.weeks().get(2).opensOn()).as("a week after the last one began").isEqualTo(START.plusDays(10));

        Schedule standard = Schedule.of(addOn.weeksAt(2), START, done, START.plusDays(9), true);
        assertThat(standard.weeks().get(1).state()).isEqualTo(OPEN);
    }

    @Test
    void theCalmProgrammeHasTheSameWeeksAtEveryPace() {
        assertThat(files.calm().weeksAt(3)).isEqualTo(calm).isEqualTo(files.calm().weeksAt(5));
    }

    /** Does up to so many open sessions each day until the programme is finished. Returns that day. */
    private int simulate(List<Week> weeks, IntUnaryOperator sessionsOnDay) {
        for (int day = 0; day < 365; day++) {
            for (int n = 0; n < sessionsOnDay.applyAsInt(day); n++) {
                Schedule before = Schedule.of(weeks, START, done, START.plusDays(day), true);
                List<String> open = new ArrayList<>();
                before.weeks().forEach(week -> week.sessions().stream().filter(one -> one.state() == State.OPEN)
                        .forEach(one -> open.add(one.session().id())));
                // The current week first, then what was left from earlier ones
                before.weeks().get(before.currentWeek() - 1).sessions().stream().filter(one -> one.state() == OPEN)
                        .map(one -> one.session().id()).findFirst().ifPresent(id -> open.addFirst(id));
                if (open.isEmpty()) {
                    break;
                }
                done(open.getFirst(), day);
            }
            if (Schedule.of(weeks, START, done, START.plusDays(day), true).finished()) {
                return day;
            }
        }
        throw new AssertionError("Never finished");
    }

    private void week1CoresDone(int day) {
        List.of("CP-W1-S1", "CP-W1-S2", "CP-W1-S3").forEach(id -> done(id, day));
    }

    private void done(String sessionId, int day) {
        done.put(sessionId, START.plusDays(day));
    }

    private Schedule on(int day) {
        return Schedule.of(calm, START, done, START.plusDays(day), true);
    }

    private static List<State> states(Schedule schedule, int week) {
        return schedule.weeks().get(week - 1).sessions().stream().map(SessionState::state).toList();
    }
}
