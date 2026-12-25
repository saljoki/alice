package app.alice.analytics.internal;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import app.alice.BackendTest;
import app.alice.analytics.internal.Reports.ActivityUse;
import app.alice.analytics.internal.Reports.CheckinRate;
import app.alice.analytics.internal.Reports.Step;
import app.alice.checkin.MovableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** Counts everyone, so it uses a period in which no other test records anything, and rolls back. */
@BackendTest
@Import(MovableClock.class)
@Transactional
class ReportsTest {

    private static final LocalDate MONDAY = LocalDate.of(2031, 6, 2);
    private static final LocalDate NEXT_MONDAY = MONDAY.plusDays(7);

    @Autowired
    Reports reports;
    @Autowired
    AnalyticsService analytics;
    @Autowired
    AnalyticsPurge purge;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    MovableClock.Settable clock;

    @BeforeEach
    void startEmpty() {
        jdbc.sql("DELETE FROM analytics_event").update();
    }

    @Test
    void onboardingCountsPeopleWhoStartedInThePeriodAndHidesSmallGroups() {
        List<UUID> people = people(12);
        people.forEach(user -> track(user, "2031-06-02T00:00:00Z", "onboarding_started", Map.of()));
        people.forEach(user -> track(user, "2031-06-09T10:00:00Z", "measure_completed", Map.of("instrument_id", "active_days")));
        people.forEach(user -> track(user, "2031-06-09T11:00:00Z", "measure_completed", Map.of("instrument_id", "active_days")));
        people.subList(0, 10).forEach(user -> measured(user, "fitness"));
        people.subList(0, 9).forEach(user -> measured(user, "loneliness"));
        people(10).forEach(user -> track(user, "2031-06-09T00:00:00Z", "onboarding_started", Map.of()));

        assertThat(reports.onboardingDropOff(MONDAY, NEXT_MONDAY)).hasSize(13).startsWith(
                new Step("onboarding_started", 12), new Step("active_days", 12), new Step("fitness", 10),
                new Step("loneliness", null), new Step("pss10", null));
    }

    @Test
    void theCheckinRateCountsMissedDaysFromTheDayOnboardingWasFinished() {
        List<UUID> people = people(10);
        // Half could check in on all 7 days, and half from Friday on, which is 3 days.
        people.subList(0, 5).forEach(user -> track(user, "2031-05-20T10:00:00Z", "onboarding_completed", Map.of()));
        people.subList(5, 10).forEach(user -> track(user, "2031-06-06T10:00:00Z", "onboarding_completed", Map.of()));
        people.subList(0, 5).forEach(user -> track(user, "2031-06-01T23:00:00Z", "checkin_completed", Map.of()));
        // Two check-ins that reach us on one UTC day are for two days: one came late, or was made just after midnight.
        people.subList(0, 5).forEach(user -> track(user, "2031-06-03T08:00:00Z", "checkin_completed", Map.of()));
        people.subList(0, 5).forEach(user -> track(user, "2031-06-03T09:00:00Z", "checkin_completed", Map.of()));
        people.forEach(user -> track(user, "2031-06-07T08:00:00Z", "checkin_completed", Map.of()));
        people.forEach(user -> track(user, "2031-06-09T00:00:00Z", "checkin_completed", Map.of()));

        CheckinRate rate = reports.checkinRate(MONDAY, NEXT_MONDAY).orElseThrow();

        assertThat(rate).isEqualTo(new CheckinRate(10, 20, 50));
        assertThat(rate.rate()).isEqualTo(0.4);
        assertThat(reports.checkinRate(LocalDate.of(2031, 5, 1), MONDAY)).as("only 5 people had joined").isEmpty();
    }

    @Test
    void checkinsFromBeforeThePeriodThatArriveInItCannotPushTheRateAboveOne() {
        List<UUID> people = people(10);
        people.forEach(user -> track(user, "2031-05-20T10:00:00Z", "onboarding_completed", Map.of()));
        for (int i = 0; i < 9; i++) {
            people.forEach(user -> track(user, "2031-06-03T08:00:00Z", "checkin_completed", Map.of()));
        }

        assertThat(reports.checkinRate(MONDAY, NEXT_MONDAY)).contains(new CheckinRate(10, 70, 70));
    }

    @Test
    void activitiesHideThoseUsedByFewAndRatingsGivenByFew() {
        List<UUID> people = people(11);
        people.forEach(user -> used(user, "CAL-01"));
        people.subList(0, 10).forEach(user -> used(user, "CAL-01"));
        people.subList(0, 5).forEach(user -> rated(user, "CAL-01", 5));
        people.subList(5, 10).forEach(user -> rated(user, "CAL-01", 2));
        people.subList(0, 10).forEach(user -> used(user, "MOV-05"));
        people.subList(0, 9).forEach(user -> rated(user, "MOV-05", 1));
        people.subList(0, 9).forEach(user -> used(user, "CAL-02"));
        people.subList(0, 9).forEach(user -> used(user, "CAL-02"));

        assertThat(reports.activities(MONDAY, NEXT_MONDAY)).containsExactly(
                new ActivityUse("CAL-01", 11, 21, 3.5), new ActivityUse("MOV-05", 10, 10, null));
        assertThat(reports.activities(NEXT_MONDAY, NEXT_MONDAY.plusDays(7))).isEmpty();
    }

    @Test
    void oldEventsBecomeDailyCountsWithoutSmallGroups() {
        List<UUID> people = people(10);
        people.forEach(user -> used(user, "CAL-01"));
        people.forEach(user -> used(user, "CAL-02"));
        people.subList(0, 9).forEach(user -> rated(user, "CAL-01", 5));
        people.forEach(user -> track(user, "2031-06-05T00:00:00Z", "checkin_completed", Map.of()));

        purge.purgeBefore(Instant.parse("2031-06-05T18:00:00Z"));
        purge.purgeBefore(Instant.parse("2031-06-05T19:00:00Z"));

        assertThat(jdbc.sql("SELECT CONCAT(day, ' ', name, ' ', events) FROM analytics_day").query(String.class).list())
                .containsExactly("2031-06-04 activity_completed 20");
        assertThat(jdbc.sql("SELECT DISTINCT name FROM analytics_event").query(String.class).list())
                .containsExactly("checkin_completed");
    }

    private void measured(UUID user, String questionnaire) {
        track(user, "2031-06-02T12:00:00Z", "measure_completed", Map.of("instrument_id", questionnaire));
    }

    private void used(UUID user, String activity) {
        track(user, "2031-06-04T12:00:00Z", "activity_completed", Map.of("activity_id", activity));
    }

    private void rated(UUID user, String activity, int rating) {
        track(user, "2031-06-04T12:30:00Z", "activity_rated", Map.of("activity_id", activity, "rating", rating));
    }

    private void track(UUID user, String at, String event, Map<String, ?> properties) {
        clock.set(at);
        analytics.track(user, event, properties);
    }

    private static List<UUID> people(int count) {
        List<UUID> people = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            people.add(UUID.randomUUID());
        }
        return people;
    }
}
