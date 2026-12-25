package app.alice.plan.internal;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import app.alice.BackendTest;
import app.alice.TestUsers;
import app.alice.account.Accounts;
import app.alice.account.Accounts.Account;
import app.alice.account.Profile;
import app.alice.allocation.Allocation;
import app.alice.allocation.Allocation.Breathing;
import app.alice.allocation.Allocation.FocusArea;
import app.alice.allocation.Allocation.Journalling;
import app.alice.allocation.Allocations;
import app.alice.analytics.Analytics;
import app.alice.checkin.Checkins;
import app.alice.checkin.Checkins.Checkin;
import app.alice.common.Uuids;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockReset;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static app.alice.TestUsers.signedIn;
import static app.alice.allocation.Allocation.FocusArea.CALM;
import static app.alice.allocation.Allocation.FocusArea.CONNECT;
import static app.alice.allocation.Allocation.FocusArea.MOVE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/** The plan and SOS endpoints on a real database. What other modules say about the user is made up here. */
@BackendTest
class PlanApiTest {

    /** Primary instead of overriding, so that the real modules still start with their own beans. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Neighbours {

        @Bean
        @Primary
        Accounts madeUpAccounts() {
            return mock(Accounts.class, MockReset.before());
        }

        @Bean
        @Primary
        Allocations madeUpAllocations() {
            return mock(Allocations.class, MockReset.before());
        }

        @Bean
        @Primary
        Checkins madeUpCheckins() {
            return mock(Checkins.class, MockReset.before());
        }

        @Bean
        @Primary
        Analytics madeUpAnalytics() {
            return mock(Analytics.class, MockReset.before());
        }
    }

    @Autowired
    Accounts accounts;
    @Autowired
    Allocations allocations;
    @Autowired
    Checkins checkins;
    @Autowired
    Analytics analytics;
    @Autowired
    MockMvcTester mvc;
    @Autowired
    JsonMapper json;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    ApplicationEventPublisher events;
    @Autowired
    PlatformTransactionManager transactions;
    @Autowired
    PlanPersonalData personalData;

    private UUID user;
    private ZoneId zone = ZoneId.of("Europe/London");
    private Instant now = Instant.parse("2026-01-05T09:00:00Z"); // A Monday
    private int daysPerWeek = 3;

    @BeforeEach
    void describeTheUser() {
        user = TestUsers.create(jdbc);
        when(accounts.today(any())).thenAnswer(call -> now.atZone(zone).toLocalDate());
        when(accounts.get(any())).thenAnswer(call -> new Account(call.getArgument(0), now, zone,
                new Profile(1980, null, daysPerWeek, 30, null, null)));
        when(allocations.current(any())).thenReturn(Optional.empty());
        when(checkins.latest(any(), anyInt())).thenReturn(List.of());
    }

    @Test
    void withoutAFlexiblePlanThereIsNoWeek() {
        assertThat(get("/api/plan/week")).hasStatusOk().bodyJson().isStrictlyEqualTo("{\"status\": \"none\"}");

        accept(Allocation.Plan.CORE_ONLY, CALM);
        assertThat(get("/api/plan/week")).hasStatusOk().bodyJson().isStrictlyEqualTo("{\"status\": \"none\"}");
        assertThat(mvc.get().uri("/api/plan/week")).hasStatus(401);
    }

    @Test
    void thePlanStartsWhenTheUserAcceptsAndRunsAnExtraWeekFromAFriday() {
        now = Instant.parse("2026-01-09T18:00:00Z");
        accept(MOVE);
        assertThat(count("plan_week")).isEqualTo(1);

        now = Instant.parse("2026-01-18T12:00:00Z");
        JsonNode week = week();
        assertThat(week.get("weekStart").asString()).isEqualTo("2026-01-09");
        assertThat(week.get("weekEnd").asString()).isEqualTo("2026-01-18");
        assertThat(week.get("done").asInt()).isZero();
        assertThat(week.get("total").asInt()).isEqualTo(3);
        assertThat(slotJson(week, 0)).isEqualTo("""
                {"id":"%s","position":1,"status":"planned","rating":null,"activity":{"id":"MOV-05","name":"Just walk","pillars":["move"],\
                "kind":"away","minutes":30,"summary":"Walk for as long as you like. Any movement counts, and there is no target."}}"""
                .formatted(slotId(week, 0)));
        assertThat(jdbc.sql("SELECT DISTINCT release_id FROM plan_slot WHERE user_id = ?").param(Uuids.toBytes(user)).query(String.class).single())
                .contains("+");
    }

    @Test
    void acceptingAgainChangesNothing() {
        accept(MOVE);
        JsonNode week = week();

        accept(MOVE);

        assertThat(week()).isEqualTo(week);
    }

    @ParameterizedTest
    @CsvSource({
            "Europe/London, 2026-03-23T09:00:00Z, 2026-03-29T22:59:59Z, 2026-03-29T23:00:00Z, 2026-03-30", // Clocks went forward that Sunday
            "Europe/London, 2026-10-19T09:00:00Z, 2026-10-25T23:59:59Z, 2026-10-26T00:00:00Z, 2026-10-26", // Clocks went back that Sunday
            "Pacific/Auckland, 2026-01-05T09:00:00Z, 2026-01-11T10:59:59Z, 2026-01-11T11:00:00Z, 2026-01-12",
            "America/Los_Angeles, 2026-01-05T18:00:00Z, 2026-01-12T07:59:59Z, 2026-01-12T08:00:00Z, 2026-01-12"})
    void aNewWeekStartsAtMidnightOnMondayWhereTheUserIs(String timeZone, Instant accepted, Instant stillSunday, Instant monday, String weekStart) {
        zone = ZoneId.of(timeZone);
        now = accepted;
        accept(CALM);
        JsonNode first = week();

        now = stillSunday;
        assertThat(week()).isEqualTo(first);
        now = monday;
        assertThat(week().get("weekStart").asString()).isEqualTo(weekStart);
        assertThat(activities(week())).doesNotContain(activity(first, 0), activity(first, 2));
    }

    @Test
    void travellingWestOverMidnightDoesNotBringLastWeekBack() {
        accept(CALM);
        now = Instant.parse("2026-01-12T09:00:00Z");
        JsonNode week = week();

        zone = ZoneId.of("Pacific/Honolulu");

        assertThat(week()).isEqualTo(week);
    }

    @Test
    void weeksAwayAreNotFilledIn() {
        accept(CALM);
        now = Instant.parse("2026-02-04T09:00:00Z");

        assertThat(week().get("weekStart").asString()).isEqualTo("2026-02-02");
        assertThat(jdbc.sql("SELECT number FROM plan_week WHERE user_id = ? ORDER BY number").param(Uuids.toBytes(user)).query(Integer.class).list())
                .containsExactly(1, 2);
    }

    @Test
    void readingANewWeekOnTwoDevicesAtOnceCreatesItOnce() throws Exception {
        accept(MOVE, CONNECT);
        now = Instant.parse("2026-01-12T09:00:00Z");

        List<JsonNode> weeks = atOnce(8, this::week);

        assertThat(weeks).containsOnly(weeks.getFirst());
        assertThat(count("plan_week")).isEqualTo(2);
        assertThat(count("plan_slot")).isEqualTo(6);
    }

    @Test
    void theFirstWeekIsCreatedOnceWhenReadOnSeveralDevicesAtOnce() throws Exception {
        when(allocations.current(user)).thenReturn(Optional.of(allocation(Allocation.Plan.FLEXIBLE, MOVE)));

        List<JsonNode> weeks = atOnce(8, this::week);

        assertThat(weeks).containsOnly(weeks.getFirst());
        assertThat(count("plan_week")).isEqualTo(1);
    }

    @Test
    void anotherFocusAreaReplacesOnlyWhatIsNotDone() {
        accept(CALM);
        JsonNode before = week();
        complete(slotId(before, 0), UUID.randomUUID(), false);

        accept(MOVE);

        JsonNode after = week();
        assertThat(slotId(after, 0)).isEqualTo(slotId(before, 0));
        assertThat(activities(after)).containsExactly(activity(before, 0), "MOV-05", "CAL-06");
        assertThat(after.get("done").asInt()).isEqualTo(1);
        assertThat(after.get("weekStart")).isEqualTo(before.get("weekStart"));
    }

    @Test
    void aMissedPlanChangeIsCaughtUpWhenTheWeekIsRead() {
        accept(CALM);
        when(allocations.current(user)).thenReturn(Optional.of(allocation(Allocation.Plan.FLEXIBLE, MOVE)));

        assertThat(activities(week())).contains("MOV-05", "CAL-06");
    }

    @Test
    void anActivityCanBeSwappedForOneOfTheAlternatives() {
        accept(CALM);
        JsonNode week = week();
        String slot = slotId(week, 0);
        List<String> alternatives = body(get("/api/plan/slots/" + slot + "/alternatives")).get("alternatives").valueStream()
                .map(option -> option.get("id").asString()).toList();

        assertThat(alternatives).contains("CAL-07", "CAL-03").doesNotContainAnyElementsOf(activities(week)).doesNotContain("CAL-08");
        assertThat(post("/api/plan/slots/" + slot + "/swap", "{\"activityId\": \"CAL-08\"}")).hasStatus(422).bodyJson()
                .extractingPath("$.code").isEqualTo("invalid_activity");
        assertThat(post("/api/plan/slots/" + slot + "/swap", "{}")).hasStatus(400);

        JsonNode swapped = body(post("/api/plan/slots/" + slot + "/swap", "{\"activityId\": \"CAL-07\"}"));
        assertThat(activity(swapped, 0)).isEqualTo("CAL-07");
        assertThat(slotId(swapped, 0)).isEqualTo(slot);
        assertThat(body(post("/api/plan/slots/" + slot + "/swap", "{\"activityId\": \"CAL-07\"}"))).isEqualTo(swapped);

        // Neither the one swapped out nor the one swapped in comes back the next week
        now = Instant.parse("2026-01-12T09:00:00Z");
        assertThat(activities(week())).doesNotContain(activity(week, 0), "CAL-07");
    }

    @Test
    void aSwapToAnotherPillarCanBeUndone() {
        accept(CALM);
        String slot = slotId(week(), 1);
        assertThat(activity(week(), 1)).isEqualTo("MOV-05");

        assertThat(activity(body(post("/api/plan/slots/" + slot + "/swap", "{\"activityId\": \"CAL-07\"}")), 1)).isEqualTo("CAL-07");

        assertThat(activity(body(post("/api/plan/slots/" + slot + "/swap", "{\"activityId\": \"MOV-05\"}")), 1)).isEqualTo("MOV-05");
    }

    @Test
    void aSkippedActivityCanStillBeSwappedOrDone() {
        accept(CALM);
        String first = slotId(week(), 0);
        String second = slotId(week(), 1);

        assertThat(status(post("/api/plan/slots/" + first + "/skip", ""), 0)).isEqualTo("skipped");
        assertThat(status(post("/api/plan/slots/" + first + "/skip", ""), 0)).isEqualTo("skipped");
        assertThat(status(post("/api/plan/slots/" + first + "/swap", "{\"activityId\": \"CAL-07\"}"), 0)).isEqualTo("planned");
        post("/api/plan/slots/" + second + "/skip", "");
        assertThat(status(complete(second, UUID.randomUUID(), false), 1)).isEqualTo("done");
        assertCode(post("/api/plan/slots/" + second + "/skip", ""), 409, "already_done");
        assertCode(post("/api/plan/slots/" + second + "/swap", "{\"activityId\": \"CAL-07\"}"), 409, "already_done");
    }

    @Test
    void aCompletionCountsOnceEvenWhenSentTwiceAtOnce() throws Exception {
        accept(CALM);
        String slot = slotId(week(), 0);
        UUID completion = UUID.randomUUID();

        List<JsonNode> weeks = atOnce(4, () -> body(complete(slot, completion, false)));

        assertThat(weeks).containsOnly(weeks.getFirst());
        assertThat(weeks.getFirst().get("done").asInt()).isEqualTo(1);
        assertThat(count("activity_session")).isEqualTo(1);
        verify(analytics).track(user, "activity_completed", Map.of("activity_id", "CAL-01", "duration_s", 540));
        assertCode(complete(slotId(week(), 1), completion, false), 409, "completion_id_reused");
    }

    @Test
    void stoppingEarlyIsLoggedAndLeavesTheActivityOpen() {
        accept(CALM);
        String slot = slotId(week(), 0);

        assertThat(status(complete(slot, UUID.randomUUID(), true), 0)).isEqualTo("planned");
        assertThat(count("activity_session")).isEqualTo(1);
        verify(analytics, never()).track(any(), anyString(), any());
        assertThat(body(get("/api/history")).get("items")).isEmpty();
        assertThat(status(complete(slot, UUID.randomUUID(), false), 0)).isEqualTo("done");
    }

    @Test
    void allFinishedActivitiesAreCountedForGoodRepeatsIncluded() {
        accept(CALM);
        assertThat(week().get("doneEver").asInt()).isZero();
        String slot = slotId(week(), 0);
        complete(slot, UUID.randomUUID(), true);
        complete(slot, UUID.randomUUID(), false);
        complete(slot, UUID.randomUUID(), false);

        now = Instant.parse("2026-01-12T09:00:00Z");

        assertThat(week().get("done").asInt()).isZero();
        assertThat(week().get("doneEver").asInt()).isEqualTo(2);
    }

    @Test
    void repeatingACompletionStillWorksWhenTheSlotHasGone() {
        accept(CALM);
        String slot = slotId(week(), 0);
        UUID completion = UUID.randomUUID();
        complete(slot, completion, true);

        accept(MOVE);

        assertThat(complete(slot, completion, true)).hasStatusOk();
        assertThat(count("activity_session")).isEqualTo(1);
    }

    @Test
    void whatWasFinishedOfflineCountsOnItsOwnDayAndInItsOwnWeek() {
        zone = ZoneId.of("Pacific/Auckland");
        Instant arrival = Instant.now();
        LocalDate day = arrival.atZone(zone).toLocalDate().minusDays(13);
        now = day.atStartOfDay(zone).toInstant();
        accept(CALM);
        String slot = slotId(week(), 0);
        now = arrival;
        complete(slotId(week(), 1), UUID.randomUUID(), false);
        UUID completion = UUID.randomUUID();
        // Half past midnight there is still the day before in UTC
        String finishedAt = day.atTime(0, 30).atZone(zone).toInstant().toString();

        JsonNode week = body(completeAt(slot, completion, finishedAt));

        assertThat(body(completeAt(slot, completion, finishedAt))).as("sent twice").isEqualTo(week);
        assertThat(week.get("done").asInt()).as("this week has its own").isEqualTo(1);
        assertThat(jdbc.sql("SELECT status FROM plan_slot WHERE id = ?").param(Uuids.toBytes(UUID.fromString(slot))).query(String.class).single())
                .isEqualTo("DONE");
        assertThat(body(get("/api/history")).get("items").valueStream().map(item -> item.get("completedOn").asString()))
                .containsExactly(arrival.atZone(zone).toLocalDate().toString(), day.toString());
    }

    @Test
    void aFinishedActivityArrivesAtMostAsLateAsACheckin() {
        now = Instant.now();
        accept(CALM);
        String slot = slotId(week(), 0);
        Instant earliest = now.atZone(zone).toLocalDate().minusDays(14).atStartOfDay(zone).toInstant();

        for (String tooOld : List.of(earliest.minusMillis(1).toString(), "-1000000000-01-01T00:00:00Z")) {
            assertCode(completeAt(slot, UUID.randomUUID(), tooOld), 422, "invalid_date");
        }
        assertThat(count("activity_session")).isZero();
        assertThat(completeAt(slot, UUID.randomUUID(), earliest.toString())).hasStatusOk();
    }

    @ParameterizedTest
    @ValueSource(strings = {"2126-01-01T00:00:00Z", "+1000000000-12-31T23:59:59Z"})
    void nothingIsFinishedInTheFuture(String finishedAt) {
        now = Instant.now();
        accept(CALM);

        assertThat(status(completeAt(slotId(week(), 0), UUID.randomUUID(), finishedAt), 0)).isEqualTo("done");

        assertThat(body(get("/api/history")).get("items").get(0).get("completedOn").asString()).isEqualTo(accounts.today(user).toString());
        assertThat(jdbc.sql("SELECT recorded_at FROM activity_session WHERE user_id = ?").param(Uuids.toBytes(user))
                .query(LocalDateTime.class).single()).isBeforeOrEqualTo(LocalDateTime.now(ZoneOffset.UTC));
    }

    @Test
    void whatWasDoneCountsEvenIfItWasSwappedMeanwhile() {
        accept(CALM);
        String slot = slotId(week(), 0);
        UUID completion = UUID.randomUUID();
        swap(slot, "CAL-07");

        complete(slot, UUID.randomUUID(), "CAL-01", true);
        assertThat(activity(week(), 0)).as("stopping early changes nothing").isEqualTo("CAL-07");
        JsonNode week = body(complete(slot, completion, "CAL-01", false));

        assertThat(activity(week, 0)).isEqualTo("CAL-01");
        assertThat(week.get("slots").get(0).get("status").asString()).isEqualTo("done");
        assertThat(body(complete(slot, completion, "CAL-01", false))).isEqualTo(week);
        assertThat(history()).containsExactly("Breathing meditation, null");
        verify(analytics).track(user, "activity_completed", Map.of("activity_id", "CAL-01", "duration_s", 540));
        assertCode(complete(slot, UUID.randomUUID(), "CAL-12", false), 422, "invalid_activity");
        assertCode(complete(slot, UUID.randomUUID(), "nothing", false), 422, "invalid_activity");
    }

    @Test
    void whatWasDoneCountsInTheSlotThatHasItByNow() {
        accept(CALM);
        String first = slotId(week(), 0);
        String second = slotId(week(), 1);
        UUID completion = UUID.randomUUID();
        swap(first, "CAL-07");
        swap(second, "CAL-01");

        JsonNode week = body(complete(first, completion, "CAL-01", false));

        assertThat(activities(week)).startsWith("CAL-07", "CAL-01");
        assertThat(week.get("slots").valueStream().map(slot -> slot.get("status").asString())).startsWith("planned", "done");
        assertThat(body(complete(first, completion, "CAL-01", false))).isEqualTo(week);
        assertThat(count("activity_session")).isEqualTo(1);
    }

    @Test
    void twoWindowsCanBothFinishTheirActivityInOneSlot() {
        accept(CALM);
        String slot = slotId(week(), 0);
        swap(slot, "CAL-07");
        complete(slot, UUID.randomUUID(), "CAL-07", false);
        post("/api/plan/slots/" + slot + "/rating", "{\"rating\": 2}");

        JsonNode week = body(complete(slot, UUID.randomUUID(), "CAL-01", false));

        assertThat(activity(week, 0)).isEqualTo("CAL-07");
        assertThat(week.get("done").asInt()).isEqualTo(1);
        assertThat(history()).as("a rating belongs to what was rated").containsExactly("Breathing meditation, null", "Noticing nature, 2");
    }

    @Test
    void onlyADoneActivityCanBeRated() {
        accept(CALM);
        String slot = slotId(week(), 0);
        assertCode(post("/api/plan/slots/" + slot + "/rating", "{\"rating\": 4}"), 409, "not_done");
        complete(slot, UUID.randomUUID(), false);

        for (String invalid : List.of("{\"rating\": 0}", "{\"rating\": 6}", "{}")) {
            assertThat(post("/api/plan/slots/" + slot + "/rating", invalid)).hasStatus(400);
        }
        post("/api/plan/slots/" + slot + "/rating", "{\"rating\": 4}");
        assertThat(body(post("/api/plan/slots/" + slot + "/rating", "{\"rating\": 4}")).get("slots").get(0).get("rating").asInt()).isEqualTo(4);
        verify(analytics).track(user, "activity_rated", Map.of("activity_id", "CAL-01", "rating", 4));
    }

    @Test
    void aSessionThatRanPastSundayMidnightStillCounts() {
        accept(CALM);
        String slot = slotId(week(), 0);
        now = Instant.parse("2026-01-12T00:05:00Z");
        week();

        assertThat(body(complete(slot, UUID.randomUUID(), false)).get("weekStart").asString()).isEqualTo("2026-01-12");
        assertThat(body(post("/api/plan/slots/" + slot + "/rating", "{\"rating\": 5}")).get("done").asInt()).isZero();
        assertThat(body(get("/api/history")).get("items")).hasSize(1);
        assertCode(post("/api/plan/slots/" + slot + "/skip", ""), 409, "week_over");
    }

    @Test
    void somebodyElsesSlotDoesNotExist() {
        accept(CALM);
        String slot = slotId(week(), 0);
        UUID stranger = TestUsers.create(jdbc);
        when(allocations.current(stranger)).thenReturn(Optional.of(allocation(Allocation.Plan.FLEXIBLE, CALM)));

        for (String path : List.of("alternatives", "session")) {
            assertCode(mvc.get().uri("/api/plan/slots/" + slot + "/" + path).with(signedIn(stranger)).exchange(), 404, "not_found");
        }
        Map<String, String> requests = Map.of("skip", "", "swap", "{\"activityId\": \"CAL-07\"}", "rating", "{\"rating\": 1}",
                "complete", completion(UUID.randomUUID(), false));
        requests.forEach((path, body) -> assertCode(postAs(stranger, "/api/plan/slots/" + slot + "/" + path, body), 404, "not_found"));
        assertThat(status(get("/api/plan/week"), 0)).isEqualTo("planned");
    }

    @Test
    void theSessionHoldsEverythingThePlayerNeeds() {
        accept(MOVE);
        JsonNode week = week();

        JsonNode walk = body(get("/api/plan/slots/" + slotId(week, 0) + "/session"));
        assertThat(walk.get("slotId").asString()).isEqualTo(slotId(week, 0));
        assertThat(walk.get("activity")).isEqualTo(week.get("slots").get(0).get("activity"));
        assertThat(walk.get("version").toString()).isEqualTo("{\"id\":\"long\",\"minutes\":30,\"eyesOpen\":true}");
        assertThat(walk.get("steps")).isNotEmpty();
        assertThat(walk.get("disclaimer").asString()).contains("stop if you feel unwell");
        assertThat(walk.get("draftContent").asBoolean()).isTrue();
        assertThat(walk.get("audioUrl").isNull()).isTrue();

        assertThat(activity(week, 1)).isEqualTo("CAL-01");
        assertThat(body(get("/api/plan/slots/" + slotId(week, 1) + "/session")).get("disclaimer").isNull()).isTrue();
    }

    @Test
    void theHistoryListsWhatWasDoneNewestFirstPageByPage() {
        accept(CALM);
        JsonNode week = week();
        complete(slotId(week, 0), UUID.randomUUID(), false);
        post("/api/plan/slots/" + slotId(week, 1) + "/complete",
                "{\"completionId\": \"%s\", \"durationSeconds\": 60, \"minutesWalked\": 25, \"stoppedEarly\": false}".formatted(UUID.randomUUID()));
        complete(slotId(week, 2), UUID.randomUUID(), false);
        post("/api/plan/slots/" + slotId(week, 1) + "/rating", "{\"rating\": 5}");

        JsonNode firstPage = body(get("/api/history?limit=2")).get("items");
        JsonNode walk = firstPage.get(1);
        assertThat(walk.toString()).isEqualTo("""
                {"id":"%s","activityName":"Just walk","pillars":["move"],"completedOn":"2026-01-05","minutes":25,"rating":5}"""
                .formatted(walk.get("id").asString()));
        JsonNode secondPage = body(get("/api/history?limit=2&before=" + walk.get("id").asString())).get("items");
        assertThat(secondPage).hasSize(1);
        assertThat(secondPage.get(0).get("minutes").asInt()).isEqualTo(9);
        assertThat(secondPage.get(0).get("activityName").asString()).isEqualTo("Breathing meditation");

        assertCode(get("/api/history?before=" + UUID.randomUUID()), 404, "not_found");
        assertThat(get("/api/history?limit=101")).hasStatus(400);
    }

    @ParameterizedTest
    @CsvSource({"0, CAL-02", "5, CAL-01"})
    void ratingsAndTheNextDaysStressDecideWhatComesBack(int stressRise, String expected) {
        daysPerWeek = 1;
        accept(CONNECT);
        List<Checkin> newestFirst = new ArrayList<>();
        when(checkins.latest(eq(user), anyInt())).thenReturn(newestFirst);
        for (int rating : List.of(2, 3, 3)) {
            String slot = slotId(week(), 0);
            assertThat(activity(week(), 0)).isEqualTo("CAL-02");
            complete(slot, UUID.randomUUID(), false);
            post("/api/plan/slots/" + slot + "/rating", "{\"rating\": %d}".formatted(rating));
            LocalDate day = accounts.today(user);
            newestFirst.addFirst(new Checkin(day, 1, 5));
            newestFirst.addFirst(new Checkin(day.plusDays(1), 1 + stressRise, 5));
            now = now.plusSeconds(7 * 86_400);
        }

        // The average is 2.8. A rise in stress takes off 0.5, which is below the minimum, so Calm fills in
        assertThat(activity(week(), 0)).isEqualTo(expected);
    }

    @Test
    void sosSuggestsCyclicSighingUntilThereIsAProfile() {
        JsonNode sos = body(get("/api/sos"));

        assertThat(sos.get("suggested").asString()).isEqualTo("SOS-02");
        assertThat(sos.get("exercises")).hasSize(3).allSatisfy(exercise -> {
            assertThat(exercise.get("rhythm")).isNotEmpty()
                    .allSatisfy(phase -> assertThat(phase.get("kind").asString()).isIn("in", "hold", "out"));
            assertThat(exercise.get("minutes").asInt()).isBetween(1, 5);
        });
    }

    @ParameterizedTest
    @CsvSource({"BOX, SOS-01", "RESONANCE, SOS-03", "CYCLIC_SIGHING, SOS-02"})
    void sosFollowsTheBreathingTypeOfTheProfile(Breathing breathing, String expected) {
        when(allocations.current(user)).thenReturn(Optional.of(TestPlan.allocation(Allocation.Plan.CORE_ONLY, List.of(CALM), breathing,
                List.of(Journalling.BRIEF_PROMPTED), false, Set.of(), now)));

        assertThat(body(get("/api/sos")).get("suggested").asString()).isEqualTo(expected);
    }

    @Test
    void anSosUseIsLoggedOncePerId() throws Exception {
        String use = sosUse(UUID.randomUUID(), "SOS-02", "8", "null");

        atOnce(4, () -> assertThat(post("/api/sos/uses", use)).hasStatus(204));

        assertThat(count("sos_use")).isEqualTo(1);
        verify(analytics).track(user, "sos_completed", Map.of("exercise_id", "SOS-02", "before", 8));
        verifyNoMoreInteractions(analytics);
        assertCode(post("/api/sos/uses", sosUse(UUID.randomUUID(), "CAL-03", "8", "3")), 422, "invalid_exercise");
        assertThat(post("/api/sos/uses", sosUse(UUID.randomUUID(), "SOS-02", "11", "3"))).hasStatus(400);
        assertThat(count("sos_use")).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1000000000-01-01T00:00:00Z", "0000-01-01T00:00:00Z", "1969-12-31T23:59:59Z", "+1000000000-12-31T23:59:59Z"})
    void anSosUseWithAnImpossibleTimeCountsAsNow(String usedAt) {
        String use = sosUse(UUID.randomUUID(), "SOS-02", "8", "3").replace("2026-01-05T09:00:00Z", usedAt);

        assertThat(post("/api/sos/uses", use)).hasStatus(204);

        assertThat(jdbc.sql("SELECT used_at FROM sos_use WHERE user_id = ?").param(Uuids.toBytes(user))
                .query(LocalDateTime.class).single()).isAfter(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(5));
    }

    @Test
    void everythingAboutAUserCanBeExportedAndDeleted() {
        accept(CALM);
        complete(slotId(week(), 0), UUID.randomUUID(), false);
        post("/api/sos/uses", sosUse(UUID.randomUUID(), "SOS-01", "8", "3"));
        UUID other = TestUsers.create(jdbc);
        when(allocations.current(other)).thenReturn(Optional.of(allocation(Allocation.Plan.FLEXIBLE, CALM)));
        mvc.get().uri("/api/plan/week").with(signedIn(other)).exchange();

        JsonNode export = json.readTree(json.writeValueAsString(personalData.export(user)));
        assertThat(export.get("weeklyPlan")).hasSize(3);
        assertThat(export.get("activitiesDone").get(0).get("activity").asString()).isEqualTo("Breathing meditation");
        assertThat(export.get("activitiesDone").get(0).get("date").asString()).isEqualTo("2026-01-05");
        assertThat(export.get("weeklyPlan").get(0).get("weekEnd").asString()).isEqualTo("2026-01-11");
        assertThat(export.get("sosExercises").get(0).get("ratingBefore").asInt()).isEqualTo(8);

        personalData.delete(user);
        personalData.delete(user);

        assertThat(personalData.tables()).allSatisfy(table -> assertThat(count(table)).as(table).isZero());
        assertThat(jdbc.sql("SELECT COUNT(*) FROM plan_slot WHERE user_id = ?").param(Uuids.toBytes(other)).query(Integer.class).single()).isEqualTo(3);
    }

    /** What the allocation module does when the user accepts. */
    private void accept(FocusArea... focusAreas) {
        accept(Allocation.Plan.FLEXIBLE, focusAreas);
    }

    private void accept(Allocation.Plan plan, FocusArea... focusAreas) {
        Allocation allocation = allocation(plan, focusAreas);
        when(allocations.current(user)).thenReturn(Optional.of(allocation));
        new TransactionTemplate(transactions).executeWithoutResult(status -> events.publishEvent(new Allocations.PlanChanged(user, allocation)));
    }

    private Allocation allocation(Allocation.Plan plan, FocusArea... focusAreas) {
        return TestPlan.allocation(plan, List.of(focusAreas), Breathing.CYCLIC_SIGHING, List.of(Journalling.BRIEF_PROMPTED), false, Set.of(), now);
    }

    private JsonNode week() {
        return body(get("/api/plan/week"));
    }

    private MvcTestResult get(String uri) {
        return mvc.get().uri(uri).with(signedIn(user)).exchange();
    }

    private MvcTestResult post(String uri, String body) {
        return postAs(user, uri, body);
    }

    private MvcTestResult postAs(UUID userId, String uri, String body) {
        return mvc.post().uri(uri).with(signedIn(userId)).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private MvcTestResult complete(String slotId, UUID completionId, boolean stoppedEarly) {
        return post("/api/plan/slots/" + slotId + "/complete", completion(completionId, stoppedEarly));
    }

    private MvcTestResult complete(String slotId, UUID completionId, String activityId, boolean stoppedEarly) {
        return post("/api/plan/slots/" + slotId + "/complete",
                completion(completionId, stoppedEarly).replace("}", ", \"activityId\": \"" + activityId + "\"}"));
    }

    private MvcTestResult completeAt(String slotId, UUID completionId, String finishedAt) {
        return post("/api/plan/slots/" + slotId + "/complete",
                completion(completionId, false).replace("}", ", \"finishedAt\": \"" + finishedAt + "\"}"));
    }

    private void swap(String slotId, String activityId) {
        assertThat(post("/api/plan/slots/" + slotId + "/swap", "{\"activityId\": \"" + activityId + "\"}")).hasStatusOk();
    }

    /** What was done and how it was rated, newest first. */
    private List<String> history() {
        return body(get("/api/history")).get("items").valueStream()
                .map(item -> item.get("activityName").asString() + ", " + item.get("rating")).toList();
    }

    private static String completion(UUID id, boolean stoppedEarly) {
        return "{\"completionId\": \"%s\", \"durationSeconds\": 540, \"stoppedEarly\": %b}".formatted(id, stoppedEarly);
    }

    private static String sosUse(UUID id, String exerciseId, String before, String after) {
        return """
                {"id": "%s", "exerciseId": "%s", "durationSeconds": 90, "before": %s, "after": %s, "usedAt": "2026-01-05T09:00:00Z",
                 "entryScreen": "home"}""".formatted(id, exerciseId, before, after);
    }

    private JsonNode body(MvcTestResult result) {
        assertThat(result).hasStatusOk();
        return json.readTree(result.getResponse().getContentAsByteArray());
    }

    private static void assertCode(MvcTestResult result, int status, String code) {
        assertThat(result).hasStatus(status).bodyJson().extractingPath("$.code").isEqualTo(code);
    }

    private String status(MvcTestResult result, int slot) {
        return body(result).get("slots").get(slot).get("status").asString();
    }

    private static String slotJson(JsonNode week, int slot) {
        return week.get("slots").get(slot).toString();
    }

    private static String slotId(JsonNode week, int slot) {
        return week.get("slots").get(slot).get("id").asString();
    }

    private static String activity(JsonNode week, int slot) {
        return activities(week).get(slot);
    }

    private static List<String> activities(JsonNode week) {
        return week.get("slots").valueStream().map(slot -> slot.get("activity").get("id").asString()).toList();
    }

    private int count(String table) {
        return jdbc.sql("SELECT COUNT(*) FROM " + table + " WHERE user_id = ?").param(Uuids.toBytes(user)).query(Integer.class).single();
    }

    private static <T> List<T> atOnce(int times, Callable<T> request) throws Exception {
        try (var threads = Executors.newFixedThreadPool(times)) {
            List<T> results = new ArrayList<>();
            for (Future<T> result : threads.invokeAll(Collections.nCopies(times, request))) {
                results.add(result.get());
            }
            return results;
        }
    }
}
