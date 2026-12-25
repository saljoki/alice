package app.alice.programme.internal;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import app.alice.BackendTest;
import app.alice.TestUsers;
import app.alice.account.Accounts;
import app.alice.allocation.Allocation;
import app.alice.allocation.Allocation.Pace;
import app.alice.allocation.Allocation.Plan;
import app.alice.allocation.Allocations;
import app.alice.allocation.Allocations.PlanChanged;
import app.alice.analytics.Analytics;
import app.alice.assessment.Assessments;
import app.alice.assessment.ScoreKey;
import app.alice.common.Uuids;
import app.alice.config.ConfigFiles;
import app.alice.config.Release;
import app.alice.plan.Activities;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static app.alice.programme.internal.Profiles.PLAIN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@BackendTest
class ProgrammeApiTest {

    private static final Neighbours NEIGHBOURS = new Neighbours();
    private static final Release.Offered EVERYTHING = new Release.Offered(true, true, false);
    private static final Instant START = Instant.parse("2026-01-07T12:00:00Z");

    @Autowired
    private Release release;
    @Autowired
    private Analytics analytics;
    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcClient db;
    @Autowired
    private ApplicationEventPublisher events;
    @Autowired
    private PlatformTransactionManager transactions;
    @Autowired
    private ProgrammePersonalData data;
    @Autowired
    private ProgrammeFiles files;

    private UUID user;

    /** Primary instead of overriding, so that the modules around this one still start with their own beans. */
    @TestConfiguration(proxyBeanMethods = false)
    static class NeighbourBeans {

        @Bean
        @Primary
        Clock testClock() {
            return NEIGHBOURS.clock;
        }

        @Bean
        @Primary
        Accounts testAccounts() {
            return NEIGHBOURS.accounts;
        }

        @Bean
        @Primary
        Allocations testAllocations() {
            return NEIGHBOURS.allocations;
        }

        @Bean
        @Primary
        Assessments testAssessments() {
            return NEIGHBOURS.assessments;
        }

        @Bean
        @Primary
        Activities testActivities(ConfigFiles files) {
            return new TestCatalogue(files);
        }

        @Bean
        @Primary
        Analytics testAnalytics() {
            return mock(Analytics.class);
        }

        @Bean
        @Primary
        Release testRelease() {
            Release release = mock(Release.class);
            when(release.offered()).thenReturn(EVERYTHING);
            return release;
        }
    }

    @BeforeEach
    void aNewUser() {
        when(release.offered()).thenReturn(EVERYTHING);
        NEIGHBOURS.clock.set(START);
        user = TestUsers.create(db);
    }

    // ---------- the Calm Programme ----------

    @Test
    void acceptingTheCalmProgrammeStartsIt() {
        assertThat(get("/api/programmes").text("$.calm")).isNull();

        choose(PLAIN.withPace(Pace.STANDARD, 4));

        Answer answer = get("/api/programmes");
        assertThat(answer.text("$.calm.programmeId")).isEqualTo("calm");
        assertThat(answer.text("$.calm.status")).isEqualTo("active");
        assertThat(answer.text("$.calm.pace")).isEqualTo("standard");
        assertThat(answer.<Integer>at("$.calm.sessionsPerWeek")).isEqualTo(4);
        assertThat(answer.<Integer>at("$.calm.currentWeek")).isEqualTo(1);
        assertThat(answer.<List<?>>at("$.calm.weeks")).hasSize(8);
        assertThat(answer.<List<?>>at("$.calm.weeks[*].sessions[*]")).hasSize(40);
        assertThat(answer.text("$.calm.weeks[0].opensOn")).isEqualTo("2026-01-07");
        assertThat(answer.text("$.calm.weeks[1].opensOn")).isNull();
        assertThat(answer.text("$.calm.weeks[0].sessions[0].state")).isEqualTo("open");
        assertThat(answer.text("$.calm.weeks[0].sessions[1].state")).isEqualTo("locked");
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 4, 5})
    void eightWeeksWithAMissedWeekAPauseAndAChangeOfPace(int perWeek) {
        choose(PLAIN.withPace(perWeek == 3 ? Pace.GENTLER : Pace.STANDARD, perWeek));

        for (int week = 1; week <= 8; week++) {
            if (week == 3) {
                NEIGHBOURS.clock.forwardDays(7);
            }
            if (week == 5) {
                put("/api/programmes/calm", "{'status': 'paused'}").is(200);
                NEIGHBOURS.clock.forwardDays(21);
                complete("CP-W5-S1", UUID.randomUUID(), null).isProblem(409, "programme_paused");
                Answer resumed = put("/api/programmes/calm", "{'status': 'active', 'sessionsPerWeek': 4}").is(200);
                assertThat(resumed.<Integer>at("$.programmes.calm.sessionsPerWeek")).isEqualTo(4);
                assertThat(resumed.<Integer>at("$.programmes.calm.currentWeek")).isEqualTo(5);
            }
            for (int session = 1; session <= perWeek; session++) {
                doSession("CP-W" + week + "-S" + session);
            }
            Answer now = get("/api/programmes");
            assertThat(now.text("$.calm.weeks[" + (week - 1) + "].state")).isEqualTo("done");
            assertThat(now.text("$.calm.status")).isEqualTo(week == 8 ? "finished" : "active");
            NEIGHBOURS.clock.forwardDays(7);
        }
        verify(analytics, times(8 * perWeek)).track(eq(user), eq("session_completed"), anyMap());
    }

    @Test
    void theNextWeekOpensAtMidnightWhereTheUserIs() {
        NEIGHBOURS.timeZones.put(user, ZoneId.of("Asia/Tokyo"));
        NEIGHBOURS.clock.set(Instant.parse("2026-01-06T15:30:00Z"));  // 7 January, 00:30 in Tokyo
        choose(PLAIN);
        week1();

        NEIGHBOURS.clock.set(Instant.parse("2026-01-13T14:59:59Z"));
        assertThat(get("/api/programmes").text("$.calm.weeks[1].state")).isEqualTo("locked");
        assertThat(get("/api/programmes").text("$.calm.weeks[1].opensOn")).isEqualTo("2026-01-14");
        complete("CP-W2-S1", UUID.randomUUID(), null).isProblem(409, "session_locked");
        get("/api/programmes/sessions/CP-W2-S1").isProblem(409, "session_locked");

        NEIGHBOURS.clock.set(Instant.parse("2026-01-13T15:00:00Z"));
        assertThat(get("/api/programmes").text("$.calm.weeks[1].state")).isEqualTo("open");
        doSession("CP-W2-S1");
    }

    @Test
    void movingToTheFlexiblePlanAndBackKeepsTheProgress() {
        choose(PLAIN);
        week1();
        choose(PLAIN.withPlan(Plan.FLEXIBLE));

        assertThat(get("/api/programmes").text("$.calm.status")).isEqualTo("paused");
        put("/api/programmes/calm", "{'status': 'active'}").isProblem(409, "not_current_plan");
        complete("CP-W1-S4", UUID.randomUUID(), null).isProblem(409, "programme_paused");
        NEIGHBOURS.clock.forwardDays(30);
        choose(PLAIN);

        Answer back = get("/api/programmes");
        assertThat(back.text("$.calm.status")).isEqualTo("active");
        assertThat(back.<Integer>at("$.calm.currentWeek")).isEqualTo(2);
        assertThat(back.<List<String>>at("$.calm.weeks[0].sessions[*].state")).containsExactly("done", "done", "done", "open", "open");
    }

    @Test
    void anotherChangeToThePlanLeavesAPauseAndTheChosenNumberAlone() {
        choose(PLAIN);
        put("/api/programmes/calm", "{'sessionsPerWeek': 3, 'status': 'paused'}").is(200);
        choose(PLAIN);  // for example other focus areas

        assertThat(get("/api/programmes").text("$.calm.status")).isEqualTo("paused");
        assertThat(get("/api/programmes").<Integer>at("$.calm.sessionsPerWeek")).isEqualTo(3);
        assertThat(get("/api/programmes").text("$.calm.pace")).isEqualTo("gentler");

        choose(PLAIN.withPace(Pace.STANDARD, 4));
        assertThat(get("/api/programmes").<Integer>at("$.calm.sessionsPerWeek")).isEqualTo(4);
    }

    @Test
    void theChosenNumberAlsoSurvivesARestart() {
        choose(PLAIN);
        finishCalm();
        put("/api/programmes/calm", "{'status': 'active', 'sessionsPerWeek': 3}").is(200);
        choose(PLAIN);  // for example other focus areas

        assertThat(get("/api/programmes").<Integer>at("$.calm.sessionsPerWeek")).isEqualTo(3);
    }

    @Test
    void aNewPaceCountsEvenIfTheNumberOfSessionsStaysTheSame() {
        choose(PLAIN.withPace(Pace.STANDARD, 3));  // someone with three days a week
        choose(PLAIN.withPace(Pace.GENTLER, 3));

        assertThat(get("/api/programmes").text("$.calm.pace")).isEqualTo("gentler");
    }

    @Test
    void paceIsThreeToFiveSessions() {
        choose(PLAIN);
        assertThat(put("/api/programmes/calm", "{'pace': 'gentler'}").is(200).<Integer>at("$.programmes.calm.sessionsPerWeek"))
                .isEqualTo(3);
        assertThat(put("/api/programmes/calm", "{'pace': 'standard'}").is(200).<Integer>at("$.programmes.calm.sessionsPerWeek"))
                .isEqualTo(5);
        put("/api/programmes/calm", "{'sessionsPerWeek': 2}").isProblem(422, "invalid_sessions_per_week");
        put("/api/programmes/calm", "{'sessionsPerWeek': 6}").isProblem(422, "invalid_sessions_per_week");
    }

    @Test
    void aFinishedProgrammeCanBeDoneAgainWhenTheUserAsks() {
        choose(PLAIN);
        finishCalm();
        put("/api/programmes/calm", "{'pace': 'gentler'}").isProblem(409, "programme_finished");
        doSession("CP-W8-S4");
        choose(PLAIN);
        assertThat(get("/api/programmes").text("$.calm.status")).as("a plan change doesn't restart it").isEqualTo("finished");

        Answer again = put("/api/programmes/calm", "{'status': 'active'}").is(200);
        put("/api/programmes/calm", "{'status': 'active'}").is(200);
        assertThat(again.text("$.programmes.calm.status")).isEqualTo("active");
        assertThat(again.<Integer>at("$.programmes.calm.currentWeek")).isEqualTo(1);
        assertThat(rows("programme_enrolment")).isEqualTo(2);
    }

    @Test
    void choosingCalmAgainLongAfterFinishingStartsAfresh() {
        choose(PLAIN);
        finishCalm();
        choose(PLAIN.withPlan(Plan.FLEXIBLE));
        assertThat(get("/api/programmes").text("$.calm.status")).isEqualTo("finished");
        NEIGHBOURS.clock.forwardDays(100);
        choose(PLAIN);

        assertThat(get("/api/programmes").text("$.calm.status")).isEqualTo("active");
        assertThat(get("/api/programmes").<Integer>at("$.calm.currentWeek")).isEqualTo(1);
    }

    // ---------- sessions ----------

    @Test
    void aSessionHasTheContentThatSuitsTheUser() {
        choose(PLAIN.withShorterMeditations());
        doSession("CP-W1-S1");

        Answer scan = get("/api/programmes/sessions/CP-W1-S2").is(200);
        assertThat(scan.text("$.title")).isEqualTo("Body scan 1");
        assertThat(scan.<Integer>at("$.minutes")).isEqualTo(10);
        assertThat(scan.<List<?>>at("$.parts")).hasSize(1);
        assertThat(scan.text("$.parts[0].type")).isEqualTo("activity");
        assertThat(scan.text("$.parts[0].activity.kind")).isEqualTo("guided");
        assertThat(scan.<Boolean>at("$.parts[0].version.eyesOpen")).isTrue();
        assertThat(scan.<List<?>>at("$.parts[0].steps")).isNotEmpty();
        assertThat(scan.<Boolean>at("$.parts[0].draftContent")).isTrue();
        assertThat(scan.<List<?>>at("$.choices")).isEmpty();
    }

    @Test
    void theUserPicksWhereASessionOffersAChoice() {
        choose(PLAIN.withJournalling(Allocation.Journalling.EXPRESSIVE, Allocation.Journalling.GRATITUDE));
        reach(5);
        List.of("CP-W5-S1", "CP-W5-S2").forEach(this::doSession);

        Answer open = get("/api/programmes/sessions/CP-W5-S3").is(200);
        assertThat(open.<List<String>>at("$.choices[*].id")).containsExactly("CAL-12", "CAL-13");
        assertThat(open.<List<?>>at("$.parts")).isEmpty();
        Answer picked = get("/api/programmes/sessions/CP-W5-S3?activityId=CAL-13").is(200);
        assertThat(picked.text("$.parts[0].activity.id")).isEqualTo("CAL-13");
        assertThat(picked.text("$.parts[0].disclaimer")).isNotBlank();
        assertThat(picked.<List<?>>at("$.choices")).isEmpty();
        get("/api/programmes/sessions/CP-W5-S3?activityId=CAL-20").isProblem(422, "invalid_choice");

        complete("CP-W5-S3", UUID.randomUUID(), null).isProblem(422, "invalid_choice");
        complete("CP-W5-S3", UUID.randomUUID(), "CAL-20").isProblem(422, "invalid_choice");
        complete("CP-W5-S3", UUID.randomUUID(), "CAL-13").is(200);
    }

    @Test
    void weekFourAsksTheQuestionsOnlyWhenTheyAreDue() {
        choose(PLAIN);
        List<ScoreKey> asked = List.of(ScoreKey.PSS10, ScoreKey.STICSA_STATE, ScoreKey.ACTIVE_DAYS, ScoreKey.LONELINESS,
                ScoreKey.PERCEIVED_FITNESS);
        asked.forEach(key -> NEIGHBOURS.score(user, key, 5));
        reach(4);  // day 21

        NEIGHBOURS.clock.set(START.plusSeconds(27 * 86_400));
        assertThat(get("/api/programmes/sessions/CP-W4-S1").<List<String>>at("$.parts[*].type")).containsExactly("activity");
        NEIGHBOURS.clock.forwardDays(1);
        Answer due = get("/api/programmes/sessions/CP-W4-S1");
        assertThat(due.<List<String>>at("$.parts[*].type")).containsExactly("activity", "questions");
        asked.forEach(key -> NEIGHBOURS.score(user, key, 6));
        assertThat(get("/api/programmes/sessions/CP-W4-S1").<List<String>>at("$.parts[*].type")).containsExactly("activity");
    }

    @Test
    void repeatingARequestCountsOnceAndRepeatingASessionCountsTwice() {
        choose(PLAIN);
        UUID completion = UUID.randomUUID();
        complete("CP-W1-S1", completion, null).is(200);
        complete("CP-W1-S1", completion, null).is(200);
        assertThat(rows("programme_completion")).isEqualTo(1);

        complete("CP-W1-S1", UUID.randomUUID(), null).is(200);
        assertThat(rows("programme_completion")).isEqualTo(2);
        put("/api/programmes/calm", "{'status': 'paused'}").is(200);
        complete("CP-W1-S1", completion, null).is(200);
        verify(analytics, times(2)).track(user, "session_completed", Map.of("session_id", "CP-W1-S1"));
    }

    @Test
    void theSameRequestAtTheSameMomentCountsOnce() {
        choose(PLAIN);
        UUID completion = UUID.randomUUID();
        List<CompletableFuture<Answer>> answers = IntStream.range(0, 6)
                .mapToObj(n -> CompletableFuture.supplyAsync(() -> complete("CP-W1-S1", completion, null))).toList();

        assertThat(answers).allSatisfy(answer -> assertThat(answer.join().<String>at("$.programmes.calm.weeks[0].sessions[0].state"))
                .isEqualTo("done"));
        assertThat(rows("programme_completion")).isEqualTo(1);
    }

    @Test
    void badRequestsAreRefused() {
        choose(PLAIN);
        String path = "/api/programmes/sessions/CP-W1-S1/complete";
        assertThat(post(path, "{'durationSeconds': 60}").status()).isEqualTo(400);
        assertThat(post(path, "{'completionId': '%s'}".formatted(UUID.randomUUID())).status()).isEqualTo(400);
        assertThat(post(path, "{'completionId': '%s', 'durationSeconds': -1}".formatted(UUID.randomUUID())).status()).isEqualTo(400);
        assertThat(post(path, "{'completionId': '%s', 'durationSeconds': 60, 'rating': 6}".formatted(UUID.randomUUID())).status())
                .isEqualTo(400);
        get("/api/programmes/sessions/CP-W9-S1").isProblem(404, "not_found");
    }

    // ---------- add-ons ----------

    @Test
    void anAddOnFromOfferToRepeat() {
        choose(PLAIN.withPlan(Plan.FLEXIBLE));
        assertThat(get("/api/programmes").text("$.addOnOffer")).isNull();
        rate(ScoreKey.LIFE_WORK, 8);
        rate(ScoreKey.LIFE_MONEY, 7);

        Answer offer = get("/api/programmes");
        assertThat(offer.<List<String>>at("$.addOnOffer.areas[*].area")).containsExactly("work");
        assertThat(offer.text("$.addOnOffer.areas[0].title")).isEqualTo("Work and job security");
        post("/api/programmes/add-ons/money/start", "").isProblem(409, "not_offered");
        post("/api/programmes/add-ons/weather/start", "").isProblem(404, "not_found");

        post("/api/programmes/add-ons/work/start", "").is(200);
        Answer started = post("/api/programmes/add-ons/work/start", "").is(200);
        assertThat(started.text("$.programmes.addOnOffer")).isNull();
        assertThat(started.text("$.programmes.addOn.programmeId")).isEqualTo("add_on_work");
        assertThat(started.<List<?>>at("$.programmes.addOn.weeks")).hasSize(4);
        assertThat(rows("programme_enrolment")).isEqualTo(1);
        post("/api/programmes/add-ons/money/start", "").isProblem(409, "add_on_running");

        List<List<String>> weeks = List.of(List.of("AO-J-W1-S1", "AO-W1-S2"), List.of("AO-W2-S1", "AO-W2-S2"),
                List.of("AO-W3-S1", "AO-W3-S2"), List.of("AO-J-W4-S1"));
        for (List<String> week : weeks) {
            week.forEach(this::doSession);
            NEIGHBOURS.clock.forwardDays(7);
        }
        Answer review = get("/api/programmes/sessions/AO-W4-S2").is(200);
        assertThat(review.<List<String>>at("$.parts[*].type")).containsExactly("area_rating", "activity");
        assertThat(review.text("$.parts[0].area")).isEqualTo("work");
        String complete = "/api/programmes/sessions/AO-W4-S2/complete";
        String body = "{'completionId': '%s', 'durationSeconds': 300, 'areaRating': %d}";
        assertThat(post(complete, body.formatted(UUID.randomUUID(), 11)).status()).isEqualTo(400);
        post(complete, body.formatted(UUID.randomUUID(), 7)).is(200);

        Answer end = get("/api/programmes");
        assertThat(end.text("$.addOn.status")).isEqualTo("finished");
        assertThat(end.<List<String>>at("$.addOnOffer.areas[*].area")).as("repeat it or try another").containsExactly("money", "work");
        assertThat(get("/api/programmes/sessions/AO-W4-S2").<List<String>>at("$.parts[*].type")).containsExactly("activity");
        doSession("AO-W2-S1");
        NEIGHBOURS.clock.forwardDays(1);
        assertThat(post("/api/programmes/add-ons/work/start", "").is(200).text("$.programmes.addOn.status")).isEqualTo("active");
        assertThat(rows("programme_enrolment")).isEqualTo(2);
    }

    @Test
    void aPlanAtAnotherPaceReachesTheProgrammeAndTheAddOn() {
        choose(PLAIN);
        rate(ScoreKey.LIFE_WORK, 9);
        post("/api/programmes/add-ons/work/start", "").is(200);
        doSession("AO-J-W1-S1");
        choose(PLAIN.withPace(Pace.GENTLER, 3));

        Answer now = get("/api/programmes");
        assertThat(now.<Integer>at("$.calm.sessionsPerWeek")).isEqualTo(3);
        assertThat(now.text("$.addOn.pace")).isEqualTo("gentler");
        assertThat(now.<Integer>at("$.addOn.sessionsPerWeek")).isEqualTo(1);
        assertThat(now.<List<?>>at("$.addOn.weeks")).hasSize(8);
        assertThat(now.text("$.addOn.weeks[0].sessions[0].state")).isEqualTo("done");

        put("/api/programmes/add-on", "{'sessionsPerWeek': 2}").is(200);
        choose(PLAIN.withPace(Pace.GENTLER, 3));  // for example other focus areas
        assertThat(get("/api/programmes").<Integer>at("$.addOn.sessionsPerWeek")).as("their own choice").isEqualTo(2);
    }

    @Test
    void anAddOnThatHelpedIsNotOfferedAgain() {
        choose(PLAIN);
        rate(ScoreKey.LIFE_UNCERTAINTY, 9);
        post("/api/programmes/add-ons/uncertainty/start", "").is(200);
        assertThat(get("/api/programmes/sessions/AO-U-W1-S1").<List<String>>at("$.parts[*].type")).as("rated today")
                .containsExactly("activity");
        NEIGHBOURS.clock.forwardDays(7);
        assertThat(get("/api/programmes/sessions/AO-U-W1-S1").<List<String>>at("$.parts[*].type"))
                .containsExactly("area_rating", "activity");
        for (List<String> week : List.of(List.of("AO-U-W1-S1", "AO-W1-S2"), List.of("AO-W2-S1", "AO-W2-S2"),
                List.of("AO-W3-S1", "AO-W3-S2"), List.of("AO-U-W4-S1"))) {
            week.forEach(this::doSession);
            NEIGHBOURS.clock.forwardDays(7);
        }
        post("/api/programmes/sessions/AO-W4-S2/complete",
                "{'completionId': '%s', 'durationSeconds': 300, 'areaRating': 6}".formatted(UUID.randomUUID())).is(200);

        assertThat(get("/api/programmes").text("$.addOn.status")).isEqualTo("finished");
        assertThat(get("/api/programmes").text("$.addOnOffer")).isNull();
    }

    @Test
    void theGentlerPaceIsOneSessionAWeekForEightWeeks() {
        choose(PLAIN.withPlan(Plan.FLEXIBLE).withPace(Pace.GENTLER, 3));
        rate(ScoreKey.LIFE_OTHER, 10);
        Answer started = post("/api/programmes/add-ons/other/start", "").is(200);
        assertThat(started.<Integer>at("$.programmes.addOn.sessionsPerWeek")).isEqualTo(1);
        assertThat(started.<List<?>>at("$.programmes.addOn.weeks")).hasSize(8);
        doSession("AO-G-W1-S1");
        complete("AO-W1-S2", UUID.randomUUID(), null).isProblem(409, "session_locked");

        assertThat(put("/api/programmes/add-on", "{'pace': 'standard'}").is(200).<List<?>>at("$.programmes.addOn.weeks")).hasSize(4);
        doSession("AO-W1-S2");
        put("/api/programmes/add-on", "{'sessionsPerWeek': 3}").isProblem(422, "invalid_sessions_per_week");
    }

    @Test
    void aNoIsRespectedUntilTheNextRating() {
        choose(PLAIN);
        rate(ScoreKey.LIFE_HEALTH, 9);
        NEIGHBOURS.clock.forwardDays(1);
        assertThat(post("/api/programmes/add-ons/decline", "").is(200).text("$.programmes.addOnOffer")).isNull();
        post("/api/programmes/add-ons/decline", "").is(200);
        NEIGHBOURS.clock.forwardDays(27);
        assertThat(get("/api/programmes").text("$.addOnOffer")).isNull();
        rate(ScoreKey.LIFE_HEALTH, 9);
        assertThat(get("/api/programmes").<List<String>>at("$.addOnOffer.areas[*].area")).containsExactly("health");
    }

    @Test
    void aPausedAddOnCanMakeWayForAnother() {
        choose(PLAIN);
        rate(ScoreKey.LIFE_HEALTH, 9);
        rate(ScoreKey.LIFE_MONEY, 9);
        post("/api/programmes/add-ons/health/start", "").is(200);
        Answer paused = put("/api/programmes/add-on", "{'status': 'paused'}").is(200);
        assertThat(paused.<List<String>>at("$.programmes.addOnOffer.areas[*].area")).containsExactly("money");
        Answer other = post("/api/programmes/add-ons/money/start", "").is(200);
        assertThat(other.text("$.programmes.addOn.programmeId")).isEqualTo("add_on_money");
        assertThat(other.text("$.programmes.addOn.status")).isEqualTo("active");
    }

    @Test
    void whileTheHealthAddOnRunsSoundsReplaceBodyScans() {
        choose(PLAIN);
        doSession("CP-W1-S1");
        assertThat(get("/api/programmes/sessions/CP-W1-S2").text("$.parts[0].activity.id")).isEqualTo("CAL-12");
        rate(ScoreKey.LIFE_HEALTH, 9);
        post("/api/programmes/add-ons/health/start", "").is(200);

        assertThat(get("/api/programmes/sessions/CP-W1-S2").text("$.parts[0].activity.id")).isEqualTo("CAL-18");
        assertThat(get("/api/programmes").text("$.calm.weeks[0].sessions[1].title")).isEqualTo("Resting with sounds 1");
    }

    @Test
    void twoAddOnsStartedAtTheSameMomentGiveOne() {
        choose(PLAIN);
        rate(ScoreKey.LIFE_HEALTH, 9);
        rate(ScoreKey.LIFE_MONEY, 9);
        List<Integer> statuses = List.of("health", "money", "health", "money").stream()
                .map(area -> CompletableFuture.supplyAsync(() -> post("/api/programmes/add-ons/" + area + "/start", "").status()))
                .toList().stream().map(CompletableFuture::join).toList();

        assertThat(statuses).containsOnly(200, 409);
        assertThat(db.sql("SELECT COUNT(*) FROM programme_enrolment WHERE user_id = ? AND kind = 'add_on'")
                .param(Uuids.toBytes(user)).query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void someoneWithoutAPlanGetsNoOffer() {
        choose(PLAIN.withPlan(Plan.CORE_ONLY));
        rate(ScoreKey.LIFE_WORK, 9);
        assertThat(get("/api/programmes").text("$.addOnOffer")).isNull();
    }

    // ---------- everything else ----------

    @Test
    void sessionsAreInTheHistoryBetweenTheActivitiesOfTheWeek() {
        choose(PLAIN.withPace(Pace.STANDARD, 5));
        doSession("CP-W1-S1");
        rate(ScoreKey.LIFE_HEALTH, 9);
        post("/api/programmes/add-ons/health/start", "").is(200);
        NEIGHBOURS.clock.forwardDays(1);
        doSession("CP-W1-S2");  // sounds, because of the add-on
        NEIGHBOURS.clock.forwardDays(1);
        UUID walk = UUID.randomUUID();
        db.sql("""
                INSERT INTO activity_session (user_id, id, slot_id, activity_id, stopped_early, duration_seconds, done_on, recorded_at)
                VALUES (?, ?, ?, 'MOV-05', FALSE, 600, '2026-01-09', '2026-01-09 11:00:00')""")
                .params(Uuids.toBytes(user), Uuids.toBytes(walk), Uuids.toBytes(UUID.randomUUID())).update();
        doSession("CP-W1-S3");
        put("/api/programmes/add-on", "{'status': 'paused'}").is(200);

        assertThat(get("/api/history").is(200).<List<String>>at("$.items[*].activityName"))
                .containsExactly("The breath as an anchor", "Just walk", "Resting with sounds 1", "Welcome: what mindfulness is");
        Answer firstPage = get("/api/history?limit=2");
        assertThat(firstPage.<List<String>>at("$.items[*].activityName")).containsExactly("The breath as an anchor", "Just walk");
        assertThat(firstPage.<List<String>>at("$.items[0].pillars")).containsExactly("calm");
        assertThat(firstPage.<Integer>at("$.items[0].minutes")).isEqualTo(10);
        assertThat(firstPage.<Integer>at("$.items[0].rating")).isEqualTo(4);
        assertThat(firstPage.text("$.items[0].completedOn")).isEqualTo("2026-01-09");
        Answer secondPage = get("/api/history?limit=1&before=" + walk);
        assertThat(secondPage.<List<String>>at("$.items[*].activityName")).containsExactly("Resting with sounds 1");
        Answer thirdPage = get("/api/history?limit=5&before=" + secondPage.text("$.items[0].id"));
        assertThat(thirdPage.<List<String>>at("$.items[*].activityName")).containsExactly("Welcome: what mindfulness is");

        String someoneElses = thirdPage.text("$.items[0].id");
        user = TestUsers.create(db);
        get("/api/history?before=" + someoneElses).isProblem(404, "not_found");
    }

    @Test
    void sessionsCountInTheTotalThatTheWeeklyPlanShows() {
        choose(PLAIN);
        doSession("CP-W1-S1");
        choose(PLAIN.withPlan(Plan.FLEXIBLE));
        assertThat(get("/api/plan/week").is(200).<Integer>at("$.doneEver")).isEqualTo(1);
    }

    @Test
    void theClientMayReportTheStartOfEverySession() {
        for (Programme programme : files.all()) {
            String started = programme.weeks().stream().flatMap(week -> week.sessions().stream())
                    .map(session -> "{'id': '%s', 'name': 'session_started', 'occurredAt': '%s', 'properties': {'session_id': '%s'}}"
                            .formatted(UUID.randomUUID(), START, session.id())).collect(Collectors.joining(","));
            assertThat(post("/api/events", "{'events': [" + started + "]}").status()).as(programme.id()).isEqualTo(204);
        }
    }

    @Test
    void nobodySeesOrChangesAnotherUsersProgramme() {
        choose(PLAIN);
        doSession("CP-W1-S1");
        UUID owner = user;

        user = TestUsers.create(db);
        choose(PLAIN.withPlan(Plan.FLEXIBLE));
        assertThat(get("/api/programmes").text("$.calm")).isNull();
        get("/api/programmes/sessions/CP-W1-S1").isProblem(404, "not_found");
        complete("CP-W1-S1", UUID.randomUUID(), null).isProblem(404, "not_found");
        put("/api/programmes/calm", "{'status': 'paused'}").isProblem(404, "not_found");
        assertThat(call(HttpMethod.GET, "/api/programmes", null, null).status()).isEqualTo(401);

        user = owner;
        assertThat(get("/api/programmes").text("$.calm.status")).isEqualTo("active");
    }

    @Test
    void nothingExistsWhenTheReleaseDoesNotOfferIt() {
        when(release.offered()).thenReturn(new Release.Offered(false, false, false));
        choose(PLAIN);
        rate(ScoreKey.LIFE_WORK, 9);

        assertThat(get("/api/programmes").is(200).body()).isEqualTo("{\"calm\":null,\"addOn\":null,\"addOnOffer\":null}");
        get("/api/programmes/sessions/CP-W1-S1").isProblem(404, "not_found");
        put("/api/programmes/calm", "{'status': 'active'}").isProblem(404, "not_found");
        post("/api/programmes/add-ons/work/start", "").isProblem(404, "not_found");
        assertThat(rows("programme_enrolment")).isZero();
    }

    @Test
    void exportAndDeletionCoverEverything() {
        choose(PLAIN);
        doSession("CP-W1-S1");
        rate(ScoreKey.LIFE_WORK, 9);
        NEIGHBOURS.clock.forwardDays(1);
        post("/api/programmes/add-ons/decline", "").is(200);

        assertThat(data.export(user).toString()).contains("CP-W1-S1", "calm", "declinedAtUtc");
        data.delete(user);
        data.delete(user);
        assertThat(data.tables()).allSatisfy(table -> assertThat(rows(table)).isZero());
    }

    // ---------- helpers ----------

    private void choose(Profiles profile) {
        Allocation allocation = profile.allocation();
        NEIGHBOURS.plans.put(user, allocation);
        new TransactionTemplate(transactions).executeWithoutResult(status -> events.publishEvent(new PlanChanged(user, allocation)));
    }

    private void rate(ScoreKey area, int value) {
        NEIGHBOURS.score(user, area, value);
    }

    private void week1() {
        List.of("CP-W1-S1", "CP-W1-S2", "CP-W1-S3").forEach(this::doSession);
    }

    /** Does the core sessions of every week before this one, each week on time. */
    private void reach(int week) {
        for (int done = 1; done < week; done++) {
            for (int session = 1; session <= 3; session++) {
                doSession("CP-W" + done + "-S" + session);
            }
            NEIGHBOURS.clock.forwardDays(7);
        }
    }

    private void finishCalm() {
        reach(9);
        assertThat(get("/api/programmes").text("$.calm.status")).isEqualTo("finished");
    }

    /** Opens the session, picks the first activity if there is a choice, and completes it. */
    private void doSession(String id) {
        List<String> choices = get("/api/programmes/sessions/" + id).is(200).at("$.choices[*].id");
        complete(id, UUID.randomUUID(), choices.isEmpty() ? null : choices.getFirst()).is(200);
    }

    private Answer complete(String sessionId, UUID completionId, String activityId) {
        String activity = activityId == null ? "null" : "'" + activityId + "'";
        return post("/api/programmes/sessions/" + sessionId + "/complete",
                "{'completionId': '%s', 'durationSeconds': 600, 'rating': 4, 'activityId': %s}".formatted(completionId, activity));
    }

    private int rows(String table) {
        return db.sql("SELECT COUNT(*) FROM " + table + " WHERE user_id = ?").param(Uuids.toBytes(user)).query(Integer.class).single();
    }

    private Answer get(String path) {
        return call(HttpMethod.GET, path, null, user);
    }

    private Answer post(String path, String body) {
        return call(HttpMethod.POST, path, body, user);
    }

    private Answer put(String path, String body) {
        return call(HttpMethod.PUT, path, body, user);
    }

    private Answer call(HttpMethod method, String path, String body, UUID caller) {
        try {
            var request = request(method, path);
            if (caller != null) {
                request.with(TestUsers.signedIn(caller));
            }
            if (body != null && !body.isEmpty()) {
                request.contentType(MediaType.APPLICATION_JSON).content(body.replace('\'', '"'));
            }
            MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
            return new Answer(response.getStatus(), response.getContentAsString());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    record Answer(int status, String body) {

        Answer is(int expected) {
            assertThat(status).as(body).isEqualTo(expected);
            return this;
        }

        void isProblem(int expected, String code) {
            is(expected);
            assertThat(text("$.code")).isEqualTo(code);
        }

        <T> T at(String path) {
            assertThat(status).as(body).isLessThan(500);
            return JsonPath.read(body, path);
        }

        String text(String path) {
            Object value = at(path);
            return value == null ? null : value.toString();
        }
    }
}
