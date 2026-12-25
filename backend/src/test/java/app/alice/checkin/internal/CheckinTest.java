package app.alice.checkin.internal;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import app.alice.BackendTest;
import app.alice.TestUsers;
import app.alice.checkin.Checkins.Checkin;
import app.alice.checkin.MovableClock;
import app.alice.common.ApiException;
import app.alice.common.Uuids;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static app.alice.TestUsers.signedIn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@BackendTest
@Import(MovableClock.class)
class CheckinTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 1, 20);
    private static final Instant NINE = Instant.parse("2026-01-20T09:00:00Z");

    @Autowired
    MockMvcTester mvc;
    @Autowired
    CheckinService service;
    @Autowired
    CheckinRepository checkins;
    @Autowired
    CheckinPersonalData personalData;
    @Autowired
    CheckinPurge purge;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    MovableClock.Settable clock;

    UUID user;

    @BeforeEach
    void aNewUserAtNineInTheMorning() {
        clock.set("2026-01-20T09:00:00Z");
        user = TestUsers.create(jdbc);
    }

    @Test
    void savesAndReturnsTheCheckin() {
        assertThat(put(user, "2026-01-20", 4, 7, "2026-01-20T08:59:00Z")).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"checkin": {"date": "2026-01-20", "stress": 4, "mood": 7}, "safety": null}
                """);
    }

    @Test
    void canBeChangedUntilMidnight() {
        save(TODAY, 4, 7, NINE);
        clock.set("2026-01-20T23:59:00Z");
        save(TODAY, 6, 5, clock.instant());

        assertThat(checkins.latest(user, 10)).containsExactly(new Checkin(TODAY, 6, 5));

        clock.set("2026-01-21T00:00:00Z");
        assertThat(put(user, "2026-01-20", 1, 1, "2026-01-21T00:00:00Z")).hasStatus(422).bodyJson()
                .extractingPath("$.code").isEqualTo("invalid_date");
        assertThat(checkins.on(user, TODAY)).contains(new Checkin(TODAY, 6, 5));
    }

    @Test
    void anOlderEntryThatArrivesLateDoesNotReplaceANewerOne() {
        save(TODAY, 6, 5, NINE);

        CheckinService.Saved late = save(TODAY, 2, 2, NINE.minusSeconds(60));

        assertThat(late.checkin()).isEqualTo(new Checkin(TODAY, 6, 5));
        assertThat(checkins.latest(user, 10)).containsExactly(new Checkin(TODAY, 6, 5));
        // The older entry must not have moved the time back either.
        save(TODAY, 3, 3, NINE.minusSeconds(30));
        assertThat(checkins.on(user, TODAY)).contains(new Checkin(TODAY, 6, 5));
    }

    @Test
    void aFastClockNeitherBlocksACheckinNorLaterChanges() {
        assertThat(put(user, "2026-01-20", 6, 5, "2026-01-20T11:00:00Z")).hasStatusOk();

        clock.set("2026-01-20T09:30:00Z");
        save(TODAY, 3, 3, clock.instant());

        assertThat(checkins.on(user, TODAY)).contains(new Checkin(TODAY, 3, 3));
    }

    @Test
    void repeatingARequestChangesNothing() {
        save(TODAY, 6, 5, NINE);
        save(TODAY, 6, 5, NINE);

        assertThat(checkins.latest(user, 10)).hasSize(1);
        assertThat(eventNames()).containsExactly("checkin_completed");
    }

    @Test
    void manyDaysSyncedAtOnceAndTwiceGiveOneRowPerDayAndOneSafetyEvent() throws Exception {
        List<Callable<CheckinService.Saved>> saves = IntStream.range(0, 14).<Callable<CheckinService.Saved>>mapToObj(i -> () -> {
            int daysAgo = i % 7;
            return save(TODAY.minusDays(daysAgo), 9, 2, NINE.minus(Duration.ofDays(daysAgo)));
        }).toList();
        try (ExecutorService threads = Executors.newFixedThreadPool(6)) {
            for (Future<CheckinService.Saved> saved : threads.invokeAll(saves)) {
                saved.get();
            }
        }

        assertThat(checkins.latest(user, 20)).hasSize(7);
        assertThat(safetyEvents()).isEqualTo(1);
        assertThat(eventNames()).hasSize(7).containsOnly("checkin_completed");
    }

    @Test
    void theFifthVeryHighCheckinShowsTheHelpScreenOnce() {
        for (int daysAgo = 4; daysAgo > 0; daysAgo--) {
            assertThat(save(TODAY.minusDays(daysAgo), 9, 3, NINE.minus(Duration.ofDays(daysAgo))).safety()).isNull();
        }

        assertThat(put(user, "2026-01-20", 9, 3, "2026-01-20T09:00:00Z")).bodyJson().extractingPath("$.safety")
                .asMap().containsEntry("trigger", "s2").containsEntry("display", "screen");
        // The response may have been lost, so the same request gives the same answer.
        assertThat(put(user, "2026-01-20", 9, 3, "2026-01-20T09:00:00Z")).bodyJson()
                .extractingPath("$.safety.display").isEqualTo("screen");
        // Changing the mood is not a new trigger.
        clock.forward(Duration.ofMinutes(10));
        assertThat(put(user, "2026-01-20", 9, 2, "2026-01-20T09:10:00Z")).bodyJson()
                .extractingPath("$.safety.display").isEqualTo("card");
        assertThat(safetyEvents()).isEqualTo(1);
    }

    @Test
    void theTrendShowsMissedDaysAsGapsOldestFirst() {
        save(TODAY.minusDays(3), 8, 2, NINE.minus(Duration.ofDays(3)));
        save(TODAY, 4, 7, NINE);

        assertThat(mvc.get().uri("/api/checkins?days=3").with(signedIn(user))).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"today": "2026-01-20", "days": [
                    {"date": "2026-01-18", "checkin": null},
                    {"date": "2026-01-19", "checkin": null},
                    {"date": "2026-01-20", "checkin": {"stress": 4, "mood": 7}}]}
                """);
        assertThat(mvc.get().uri("/api/checkins").with(signedIn(user))).bodyJson()
                .extractingPath("$.days.length()").isEqualTo(14);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"stress\": 11, \"mood\": 5, \"recordedAt\": \"2026-01-20T09:00:00Z\"}",
            "{\"stress\": -1, \"mood\": 5, \"recordedAt\": \"2026-01-20T09:00:00Z\"}",
            "{\"stress\": 5, \"mood\": 11, \"recordedAt\": \"2026-01-20T09:00:00Z\"}",
            "{\"stress\": 8.9, \"mood\": 5, \"recordedAt\": \"2026-01-20T09:00:00Z\"}",
            "{\"mood\": 5, \"recordedAt\": \"2026-01-20T09:00:00Z\"}",
            "{\"stress\": 5, \"mood\": 5}"})
    void refusesValuesOutsideTheSliders(String body) {
        assertThat(mvc.put().uri("/api/checkins/2026-01-20").with(signedIn(user))
                .contentType(MediaType.APPLICATION_JSON).content(body)).hasStatus(400);
        assertThat(checkins.latest(user, 1)).isEmpty();
    }

    @Test
    void refusesAMalformedDateAndASillyPeriod() {
        assertThat(put(user, "20-01-2026", 5, 5, "2026-01-20T09:00:00Z")).hasStatus(400);
        assertThat(mvc.get().uri("/api/checkins?days=0").with(signedIn(user))).hasStatus(400);
        assertThat(mvc.get().uri("/api/checkins?days=367").with(signedIn(user))).hasStatus(400);
    }

    @Test
    void averagesCountBothEndsAndIgnoreMissedDays() {
        save(TODAY.minusDays(4), 10, 5, NINE.minus(Duration.ofDays(4)));
        save(TODAY.minusDays(3), 8, 5, NINE.minus(Duration.ofDays(3)));
        save(TODAY, 3, 5, NINE);

        assertThat(checkins.averageStress(user, TODAY.minusDays(3), TODAY)).hasValue(5.5);
        assertThat(checkins.averageStress(user, TODAY.minusDays(2), TODAY.minusDays(1))).isEmpty();
        assertThat(checkins.latest(user, 2)).extracting(Checkin::stress).containsExactly(3, 8);
    }

    @Test
    void exportsAndDeletesOnlyThisUser() {
        UUID other = TestUsers.create(jdbc);
        save(TODAY, 4, 7, NINE);
        service.save(other, new Checkin(TODAY, 1, 1), NINE);

        assertThat(personalData.export(user)).isEqualTo(new CheckinPersonalData.Exported(
                List.of(new CheckinRepository.Stored(TODAY, 4, 7, NINE, NINE)), List.of()));
        personalData.delete(user);
        personalData.delete(user);

        assertThat(checkins.latest(user, 1)).isEmpty();
        assertThat(checkins.latest(other, 1)).hasSize(1);
    }

    @Test
    void oldCheckinsBecomeWeeklyAveragesOnceTheWeekIsComplete() {
        for (String day : List.of("05", "06", "11", "12", "14")) { // Monday, Tuesday, Sunday, Monday, Wednesday
            clock.set("2026-01-%sT09:00:00Z".formatted(day));
            save(LocalDate.parse("2026-01-" + day), Integer.parseInt(day) % 10, 1, clock.instant());
        }

        purge.purgeBefore(Instant.parse("2026-01-14T12:00:00Z"));
        purge.purgeBefore(Instant.parse("2026-01-18T12:00:00Z"));

        CheckinRepository.Week first = new CheckinRepository.Week(LocalDate.of(2026, 1, 5), 3, new BigDecimal("4.00"),
                new BigDecimal("1.00"));
        assertThat(((CheckinPersonalData.Exported) personalData.export(user)).weeklyAverages()).containsExactly(first);
        assertThat(checkins.latest(user, 10)).extracting(Checkin::date)
                .containsExactly(LocalDate.of(2026, 1, 14), LocalDate.of(2026, 1, 12));

        personalData.delete(user);
        assertThat(((CheckinPersonalData.Exported) personalData.export(user)).weeklyAverages()).isEmpty();
    }

    @Test
    void needsAnAccountAndASignIn() {
        assertThatThrownBy(() -> service.save(UUID.randomUUID(), new Checkin(TODAY, 1, 1), NINE))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo("not_found"));
        assertThat(mvc.get().uri("/api/checkins")).hasStatus(401);
    }

    private CheckinService.Saved save(LocalDate date, int stress, int mood, Instant recordedAt) {
        return service.save(user, new Checkin(date, stress, mood), recordedAt);
    }

    private MvcTestResult put(UUID as, String date, int stress, int mood, String recordedAt) {
        return mvc.put().uri("/api/checkins/" + date).with(signedIn(as)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"stress\": %d, \"mood\": %d, \"recordedAt\": \"%s\"}".formatted(stress, mood, recordedAt))
                .exchange();
    }

    private int safetyEvents() {
        return jdbc.sql("SELECT COUNT(*) FROM safety_event WHERE user_id = ?").param(Uuids.toBytes(user))
                .query(Integer.class).single();
    }

    private List<String> eventNames() {
        return jdbc.sql("SELECT name FROM analytics_event WHERE user_id = ?").param(Uuids.toBytes(user))
                .query(String.class).list();
    }
}
