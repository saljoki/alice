package app.alice.analytics.internal;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

import app.alice.BackendTest;
import app.alice.TestUsers;
import app.alice.checkin.MovableClock;
import app.alice.common.Uuids;
import app.alice.config.ConfigFiles;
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
class AnalyticsTest {

    private static final String SOS_OPENED = """
            {"id": "%s", "name": "sos_opened", "occurredAt": "2026-01-20T08:00:00Z", "properties": {"entry_screen": "home"}}
            """;

    @Autowired
    MockMvcTester mvc;
    @Autowired
    AnalyticsService analytics;
    @Autowired
    AnalyticsEvents events;
    @Autowired
    AnalyticsPersonalData personalData;
    @Autowired
    ConfigFiles configFiles;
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
    void theListLeavesOutWhatThisReleaseMustNotRecord() {
        assertThat(configFiles.load("analytics.yaml", AnalyticsFile.class).events().keySet())
                .contains("onboarding_started", "measure_completed", "allocation_shown", "sos_completed")
                .doesNotContain("checkin_missed", "safety_trigger_fired", "consent_given", "consent_withdrawn", "group_joined", "chat_message_sent",
                        "leaderboard_viewed", "problem_reported", "chat_distress_flagged", "wearable_connected");
    }

    @Test
    void storesABackendEventAndMarksWhatRevealsHealth() {
        analytics.track(user, "measure_completed", Map.of("instrument_id", "pss10", "duration_s", 61));
        analytics.track(user, "tier_changed", Map.of("from", "core_only", "to", "flexible", "initiated_by", "user"));

        assertThat(events.all(user)).extracting(AnalyticsEvents.Stored::name)
                .containsExactlyInAnyOrder("measure_completed", "tier_changed");
        assertThat(jdbc.sql("SELECT name FROM analytics_event WHERE user_id = ? AND reveals_health")
                .param(Uuids.toBytes(user)).query(String.class).list()).containsExactly("tier_changed");
    }

    /** Every event that the backend records, as its module sends it. */
    @Test
    void theListFitsWhatTheOtherModulesSend() {
        Map<String, Map<String, ?>> sent = Map.ofEntries(
                Map.entry("onboarding_started", Map.of()),
                Map.entry("onboarding_completed", Map.of("duration_s", 86_400L * 40)),
                Map.entry("measure_completed", Map.of("instrument_id", "safety_question")),
                Map.entry("allocation_shown", Map.of("tier", "flexible", "pace", "standard", "lead_pillars", "move+connect",
                        "add_on", "", "rule_version", configFiles.releaseId())),
                Map.entry("allocation_accepted", Map.of()),
                Map.entry("allocation_changed", Map.of("from", "flexible, move+connect, standard", "to", "core_only, , gentler")),
                Map.entry("tier_changed", Map.of("from", "core_only", "to", "calm", "initiated_by", "offer")),
                Map.entry("reallocation_offered", Map.of("reason", "week_4")),
                Map.entry("time_commitment_changed", Map.of("days_per_week", 7, "minutes_per_day", 15)),
                Map.entry("checkin_completed", Map.of()),
                Map.entry("sos_completed", Map.of("exercise_id", "SOS-01", "before", 10, "after", 0)),
                Map.entry("activity_completed", Map.of("activity_id", "MOV-05", "duration_s", 0)),
                Map.entry("activity_rated", Map.of("activity_id", "CAL-01", "rating", 1)),
                Map.entry("session_completed", Map.of("session_id", "CP-W1-S1")));
        sent.forEach((name, properties) -> analytics.track(user, name, properties));

        assertThat(events.all(user)).extracting(AnalyticsEvents.Stored::name).containsExactlyInAnyOrderElementsOf(
                configFiles.load("analytics.yaml", AnalyticsFile.class).events().entrySet().stream()
                        .filter(event -> !event.getValue().clientMaySend()).map(Map.Entry::getKey).toList());
    }

    @Test
    void aWrongEventNameFails() {
        assertThatThrownBy(() -> analytics.track(user, "checkin_complete", Map.of())).isInstanceOf(IllegalArgumentException.class);
        assertThat(events.all(user)).isEmpty();
    }

    @Test
    void inProductionAWrongEventCostsTheUserNothing() {
        new AnalyticsService(events, new EventList(Map.of()), clock, false).track(user, "checkin_complete", Map.of());
        assertThat(events.all(user)).isEmpty();
    }

    @Test
    void acceptsClientEventsOnceEach() {
        String body = SOS_OPENED.formatted(UUID.randomUUID()) + "," + SOS_OPENED.formatted(UUID.randomUUID());

        assertThat(send(body)).hasStatus(204);
        assertThat(send(body)).hasStatus(204);

        assertThat(events.all(user)).hasSize(2).allSatisfy(event -> {
            assertThat(event.occurredAt()).isEqualTo("2026-01-20T08:00:00Z");
            assertThat(event.properties()).isEqualTo(Map.of("entry_screen", "home"));
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "'name': 'made_up', 'occurredAt': '2026-01-20T08:00:00Z', 'properties': {}",
            "'name': 'onboarding_started', 'occurredAt': '2026-01-20T08:00:00Z', 'properties': {}",
            "'name': 'sos_opened', 'occurredAt': '2026-01-20T08:00:00Z'",
            "'name': 'sos_opened', 'occurredAt': '2026-01-20T08:00:00Z', 'properties': {'entry_screen': 'I feel awful'}",
            "'name': 'sos_opened', 'occurredAt': '2026-01-20T08:00:00Z', 'properties': {'entry_screen': null}",
            "'name': 'sos_opened', 'occurredAt': '2026-01-20T08:00:00Z', 'properties': {'entry_screen': {'a': 1}}",
            "'name': 'activity_started', 'occurredAt': '2026-01-20T08:00:00Z', 'properties': {'activity_id': 'CAL-01 '}",
            "'name': 'session_started', 'occurredAt': '2026-01-20T08:00:00Z', 'properties': {'session_id': 'W1'}",
            "'name': 'sos_opened', 'occurredAt': '2026-01-20T08:00:00Z', 'properties': {'entry_screen': 'home', 'note': 'x'}",
            "'name': 'sos_opened', 'occurredAt': '2026-01-20T09:05:01Z', 'properties': {'entry_screen': 'home'}",
            "'name': 'sos_opened', 'occurredAt': '2026-01-06T08:59:59Z', 'properties': {'entry_screen': 'home'}"})
    void refusesTheWholeBatchWhenOneEventIsNotAllowed(String event) {
        assertThat(send(SOS_OPENED.formatted(UUID.randomUUID()) + ", {'id': '%s', %s}".formatted(UUID.randomUUID(), event)
                .replace('\'', '"'))).hasStatus(422).bodyJson().extractingPath("$.code").isEqualTo("invalid_event");
        assertThat(events.all(user)).isEmpty();
    }

    @Test
    void refusesAnEmptyOrOversizedBatch() {
        assertThat(send("")).hasStatus(400);
        assertThat(send(String.join(",", Collections.nCopies(51, SOS_OPENED.formatted(UUID.randomUUID())))))
                .hasStatus(400);
        assertThat(send("null")).hasStatus(400);
    }

    @Test
    void theSameEventsInAnotherOrderAtTheSameMomentDoNotDeadlock() throws Exception {
        for (int round = 0; round < 5; round++) {
            List<String> batch = Stream.generate(() -> SOS_OPENED.formatted(UUID.randomUUID())).limit(20).toList();
            Callable<Integer> forwards = () -> send(String.join(",", batch)).getResponse().getStatus();
            Callable<Integer> backwards = () -> send(String.join(",", batch.reversed())).getResponse().getStatus();
            try (var threads = Executors.newFixedThreadPool(4)) {
                for (var answer : threads.invokeAll(List.of(forwards, backwards, forwards, backwards))) {
                    assertThat(answer.get()).isEqualTo(204);
                }
            }
        }
        assertThat(events.all(user)).hasSize(100);
    }

    @Test
    void exportsAndDeletesOnlyThisUser() {
        UUID other = TestUsers.create(jdbc);
        analytics.track(user, "activity_rated", Map.of("activity_id", "CAL-01", "rating", 4));
        analytics.track(other, "checkin_completed", Map.of());

        assertThat((List<?>) personalData.export(user)).singleElement()
                .isEqualTo(new AnalyticsEvents.Stored("activity_rated", clock.instant(), clock.instant(),
                        Map.of("activity_id", "CAL-01", "rating", 4)));
        personalData.delete(user);
        personalData.delete(user);

        assertThat(events.all(user)).isEmpty();
        assertThat(events.all(other)).hasSize(1);
    }

    private MvcTestResult send(String eventsJson) {
        return mvc.post().uri("/api/events").with(signedIn(user)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"events\": [" + eventsJson + "]}").exchange();
    }
}
