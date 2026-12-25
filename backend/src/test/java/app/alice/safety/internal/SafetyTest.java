package app.alice.safety.internal;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import app.alice.BackendTest;
import app.alice.TestUsers;
import app.alice.checkin.MovableClock;
import app.alice.safety.RecentStress;
import app.alice.safety.SafetyNotice;
import app.alice.safety.SafetyNotice.Display;
import app.alice.safety.Trigger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static app.alice.TestUsers.signedIn;
import static org.assertj.core.api.Assertions.assertThat;

@BackendTest
@Import(MovableClock.class)
class SafetyTest {

    private static final RecentStress FIVE_NINES = (user, count) -> Collections.nCopies(5, 9);

    @Autowired
    MockMvcTester mvc;
    @Autowired
    SafetyService safety;
    @Autowired
    SafetyValues values;
    @Autowired
    SafetyEvents events;
    @Autowired
    SafetyPersonalData personalData;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    JsonMapper json;
    @Autowired
    MovableClock.Settable clock;

    UUID user;

    @BeforeEach
    void aNewUserAtNineInTheMorning() {
        clock.set("2026-01-20T09:00:00Z");
        user = TestUsers.create(jdbc);
    }

    @Test
    void theValuesInForceAreThoseOfTheSpecification() {
        SafetyFile.Triggers triggers = values.file().triggers();

        assertThat(triggers.s2()).isEqualTo(new SafetyFile.S2(9, 5, 7, 7));
        assertThat(triggers.s3()).isEqualTo(new SafetyFile.S3(43, 27, 2, 28));
        assertThat(values.file().resources()).extracting(SafetyFile.Resource::id)
                .containsExactly("emergency", "samaritans", "shout", "nhs111", "lifeline");
    }

    @Test
    void s1ShowsTheScreenEveryTimeAndIsRecordedOnce() {
        SafetyNotice screen = new SafetyNotice(Trigger.S1, Display.SCREEN);

        assertThat(safety.safetyQuestionAnsweredYes(user, "first")).isEqualTo(screen);
        clock.forward(Duration.ofDays(1));
        assertThat(safety.safetyQuestionAnsweredYes(user, "first")).isEqualTo(screen);

        assertThat(events.all(user)).singleElement().satisfies(event -> {
            assertThat(event.trigger()).isEqualTo(Trigger.S1);
            assertThat(event.occurredAt()).isEqualTo("2026-01-20T09:00:00Z");
            assertThat(event.releaseId()).isEqualTo(values.releaseId());
            assertThat(event.shown()).isEqualTo("screen");
            assertThat(event.inputs()).isNull();
        });
        assertThat(shownOnHome()).isFalse();
    }

    @Test
    void s2FillsTheScreenThenShowsACardForAWeekThenFillsTheScreenAgain() {
        assertThat(afterCheckin(FIVE_NINES)).isEqualTo(Display.SCREEN);
        for (int day = 1; day < 7; day++) {
            clock.forward(Duration.ofDays(1));
            assertThat(afterCheckin(FIVE_NINES)).as("day " + day).isEqualTo(Display.CARD);
        }
        clock.forward(Duration.ofDays(1));
        assertThat(afterCheckin(FIVE_NINES)).isEqualTo(Display.SCREEN);

        assertThat(events.all(user)).hasSize(2).allSatisfy(event ->
                assertThat(json.readTree(event.inputs()).get("daily_stress").toString()).isEqualTo("[9,9,9,9,9]"));
    }

    @Test
    void s2AsksForSevenCheckinsAndStaysSilentWhenItDoesNotHold() {
        assertThat(safety.afterCheckin(user, clock.instant(), (id, count) -> {
            assertThat(id).isEqualTo(user);
            assertThat(count).isEqualTo(7);
            return List.of(9, 9, 9, 9);
        })).isEmpty();
        assertThat(events.all(user)).isEmpty();
    }

    @Test
    void s3ForTraitAnxiety() {
        UUID response = UUID.randomUUID();
        assertThat(safety.afterTraitAnxiety(user, UUID.randomUUID(), 42)).isEmpty();
        assertThat(events.all(user)).isEmpty();

        assertThat(safety.afterTraitAnxiety(user, response, 43)).contains(new SafetyNotice(Trigger.S3, Display.SCREEN));
        assertThat(safety.afterTraitAnxiety(user, response, 43)).contains(new SafetyNotice(Trigger.S3, Display.SCREEN));

        assertThat(events.all(user)).singleElement()
                .satisfies(event -> assertThat(json.readTree(event.inputs()).toString()).isEqualTo("{\"sticsa_trait\":[43]}"));
        assertThat(shownOnHome()).isTrue();
        clock.forward(Duration.ofDays(28));
        assertThat(shownOnHome()).isFalse();
    }

    @Test
    void s3ForPerceivedStressIsAnEventOfItsOwn() {
        safety.afterTraitAnxiety(user, UUID.randomUUID(), 50);

        assertThat(safety.afterPerceivedStress(user, UUID.randomUUID(), List.of(30))).isEmpty();
        assertThat(safety.afterPerceivedStress(user, UUID.randomUUID(), List.of(30, 27, 5)))
                .contains(new SafetyNotice(Trigger.S3, Display.SCREEN));

        assertThat(events.all(user)).hasSize(2)
                .anySatisfy(event -> assertThat(json.readTree(event.inputs()).toString()).isEqualTo("{\"pss10\":[30,27]}"));
    }

    @Test
    void s4IsRecordedOnceWithTheScreenItCameFrom() {
        UUID id = UUID.randomUUID();
        assertThat(helpOpened(id, "2026-01-20T08:30:00Z", "plan")).hasStatus(204);
        assertThat(helpOpened(id, "2026-01-20T08:30:00Z", "plan")).hasStatus(204);

        assertThat(events.all(user)).singleElement().satisfies(event -> {
            assertThat(event.trigger()).isEqualTo(Trigger.S4);
            assertThat(event.occurredAt()).isEqualTo("2026-01-20T08:30:00Z");
            assertThat(event.recordedAt()).isEqualTo("2026-01-20T09:00:00Z");
            assertThat(event.openedFrom()).isEqualTo("plan");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-01-20T11:00:00Z", "-0005-01-01T00:00:00Z", "-1000000000-01-01T00:00:00Z"})
    void s4IsNotLostToAWrongClock(String openedAt) {
        assertThat(helpOpened(UUID.randomUUID(), openedAt, "/plan")).hasStatus(204);

        assertThat(events.all(user)).singleElement()
                .satisfies(event -> assertThat(event.occurredAt()).isEqualTo("2026-01-20T09:00:00Z"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "I feel awful", "plan\\n"})
    void s4RefusesTextInPlaceOfAScreen(String screen) {
        assertThat(helpOpened(UUID.randomUUID(), "2026-01-20T09:00:00Z", screen)).hasStatus(400);
    }

    @Test
    void theHelpListIsPublicAndCacheable() {
        MvcTestResult first = mvc.get().uri("/api/safety/resources").exchange();

        assertThat(first).hasStatusOk().hasHeader(HttpHeaders.CACHE_CONTROL, "max-age=600, public");
        assertThat(first).bodyJson().extractingPath("$.version").isEqualTo(values.releaseId());
        assertThat(first).bodyJson().extractingPath("$.message").asString().startsWith("It sounds like things are hard");
        assertThat(first).bodyJson().extractingPath("$.resources[2]").asMap()
                .containsOnlyKeys("id", "name", "description", "hours", "action")
                .extractingByKey("action").isEqualTo(Map.of(
                        "type", "text", "value", "85258", "label", "Text SHOUT to 85258", "prefill", "SHOUT"));
        assertThat(first).bodyJson().doesNotHavePath("$.resources[0].action.prefill");
        assertThat(mvc.get().uri("/api/safety/resources")
                .header(HttpHeaders.IF_NONE_MATCH, first.getResponse().getHeader(HttpHeaders.ETAG))).hasStatus(304);
    }

    @Test
    void theRestNeedsASignIn() {
        assertThat(mvc.get().uri("/api/safety/card")).hasStatus(401);
        assertThat(mvc.get().uri("/api/safety/card").with(signedIn(user))).hasStatusOk().bodyJson()
                .isStrictlyEqualTo("{\"show\": false}");
    }

    @Test
    void theCardShowsWhileS2HoldsEvenIfTheScreenWasNeverSeen() {
        assertThat(helpWith(FIVE_NINES).showsCard(user)).isTrue();
        assertThat(helpWith((id, count) -> List.of(0, 0, 9, 9, 9, 9)).showsCard(user)).isFalse();
    }

    @Test
    void exportsInPlainTermsAndDeletesOnlyThisUser() {
        UUID other = TestUsers.create(jdbc);
        safety.safetyQuestionAnsweredYes(other, "first");
        safety.afterTraitAnxiety(user, UUID.randomUUID(), 60);

        JsonNode event = json.readTree(json.writeValueAsString(personalData.export(user))).get(0);
        assertThat(event.get("trigger").asString()).isEqualTo("s3");
        assertThat(event.get("explanation").asString()).isNotBlank();
        assertThat(event.get("basedOn").get("sticsa_trait").get(0).asInt()).isEqualTo(60);
        personalData.delete(user);
        personalData.delete(user);

        assertThat(events.all(user)).isEmpty();
        assertThat(events.all(other)).hasSize(1);
    }

    private Display afterCheckin(RecentStress stress) {
        Instant now = clock.instant();
        return safety.afterCheckin(user, now, stress).orElseThrow().display();
    }

    private boolean shownOnHome() {
        return helpWith((id, count) -> List.of()).showsCard(user);
    }

    private HelpService helpWith(RecentStress stress) {
        return new HelpService(events, stress, values, clock);
    }

    private MvcTestResult helpOpened(UUID id, String openedAt, String screen) {
        return mvc.post().uri("/api/safety/help-opened").with(signedIn(user)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\": \"%s\", \"openedAt\": \"%s\", \"screen\": \"%s\"}".formatted(id, openedAt, screen))
                .exchange();
    }
}
