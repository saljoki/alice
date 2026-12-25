package app.alice.allocation.internal;

import java.io.UnsupportedEncodingException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import app.alice.BackendTest;
import app.alice.TestUsers;
import app.alice.account.Accounts;
import app.alice.allocation.Allocation;
import app.alice.allocation.Allocation.Condition;
import app.alice.allocation.Allocation.FocusArea;
import app.alice.allocation.Allocation.LifeArea;
import app.alice.allocation.Allocation.Pace;
import app.alice.allocation.Allocation.Plan;
import app.alice.allocation.Allocations;
import app.alice.allocation.internal.AllocationStore.OfferStatus;
import app.alice.allocation.internal.Decision.Need;
import app.alice.allocation.internal.Neighbours.Fakes;
import app.alice.allocation.internal.Neighbours.MovableClock;
import app.alice.assessment.Assessments.Occasion;
import app.alice.assessment.Assessments.SetCompleted;
import app.alice.common.Uuids;
import app.alice.config.Release;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import static app.alice.assessment.ScoreKey.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The life of an offer: from finished questionnaires to a plan, and the weeks after. */
@BackendTest
@Import(Neighbours.class)
class AllocationOfferTest {

    private static final Person LOW_ACTIVITY = Person.average().with(ACTIVE_DAYS, 1);

    @Autowired
    MockMvcTester mvc;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    ApplicationEventPublisher events;
    @Autowired
    TransactionTemplate transactions;
    @Autowired
    Allocations allocations;
    @Autowired
    AllocationStore store;
    @Autowired
    AllocationRules rules;
    @Autowired
    Texts texts;
    @Autowired
    AllocationPersonalData personalData;
    @Autowired
    JsonMapper json;
    @Autowired
    Accounts accounts;
    @Autowired
    Fakes fakes;
    @Autowired
    MovableClock clock;

    UUID userId;

    @BeforeEach
    void newUser() {
        clock.set(MovableClock.START);
        fakes.zone = Fakes.LONDON;
        fakes.stressOn.clear();
        userId = TestUsers.create(jdbc);
        fakes.people.put(userId, LOW_ACTIVITY);
    }

    @Test
    void nothingToOfferBeforeTheQuestionnaires() {
        assertThat(get("/api/allocation")).hasStatusOk().bodyJson().isStrictlyEqualTo("{\"offer\": null, \"current\": null}");
        assertThat(allocations.current(userId)).isEmpty();
    }

    @Test
    void offersAPlanAfterOnboarding() {
        complete(Occasion.ONBOARDING);

        MvcTestResult result = get("/api/allocation");
        assertThat(result).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"current": null, "offer": {"reason": "first", "plan": "flexible", "focusAreas": ["move"],
                 "sessionsPerWeek": 3, "minutesPerDay": 30, "calm": null,
                 "style": ["You have room for a little more movement in your week."]}}""");
        assertThat(result).bodyJson().extractingPath("$.offer.why").asArray().hasSize(3);
        assertThat(allocations.current(userId)).isEmpty();
    }

    @Test
    void neverShowsAScoreOrAReasonThatLabelsTheUser() {
        fakes.people.put(userId, LOW_ACTIVITY.with(PSS10, 39).with(STICSA_TRAIT, 83).with(NEUROTICISM, 19));
        complete(Occasion.ONBOARDING);

        String offer = openOffer().toString();
        assertThat(get("/api/allocation")).bodyText().satisfies(text -> assertThat(text.replace(offer, ""))
                .doesNotContainIgnoringCase("need", "elevated", "anxi", "score", "stress", "39", "83", "19", "R0", "neurotic",
                        "journalling", "recommendedFor"));
    }

    @Test
    void storesWhyItDecided() {
        fakes.people.put(userId, LOW_ACTIVITY.with(PSS10, 30));
        complete(Occasion.ONBOARDING);

        AllocationStore.Stored stored = store.newest(userId).orElseThrow();
        assertThat(stored.result().need()).isEqualTo(Need.ELEVATED);
        assertThat(stored.inputs()).isEqualTo(LOW_ACTIVITY.with(PSS10, 30).inputs());
        assertThat(stored.rules()).extracting(Decision.FiredRule::rule).contains("R03", "R06", "R08");
        assertThat(stored.releaseId()).isEqualTo(Person.FILES.releaseId());
        assertThat(stored.decidedAt()).isEqualTo(MovableClock.START);
        assertThat(stored.offerStatus()).isEqualTo(OfferStatus.OPEN);
    }

    @Test
    void accepting() {
        UUID offer = offerAfterOnboarding();

        assertThat(post("/api/allocation/offers/" + offer + "/accept", "{}")).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"current": {"plan": "flexible", "focusAreas": ["move"], "sessionsPerWeek": 3, "minutesPerDay": 30,
                 "pace": "standard", "since": "2026-01-05"}}""");

        assertThat(get("/api/allocation")).bodyJson().extractingPath("$.offer").isNull();
        Allocation current = allocations.current(userId).orElseThrow();
        assertThat(current.plan()).isEqualTo(Plan.FLEXIBLE);
        assertThat(current.acceptedAt()).isEqualTo(MovableClock.START);
        assertThat(current.recommendedFor()).containsExactly(Condition.LOW_ACTIVITY);
        assertThat(fakes.planChangesOf(userId)).extracting(Allocations.PlanChanged::allocation).containsExactly(current);
        assertThat(store.newest(userId).orElseThrow().offerStatus()).isEqualTo(OfferStatus.ACCEPTED);
    }

    @Test
    void acceptingTwiceCountsOnce() {
        UUID offer = offerAfterOnboarding();
        accept(offer);

        assertThat(post("/api/allocation/offers/" + offer + "/accept", "{\"focusAreas\": [\"calm\"]}")).hasStatusOk()
                .bodyJson().extractingPath("$.current.focusAreas").asArray().containsExactly("move");
        assertThat(fakes.planChangesOf(userId)).hasSize(1);
        assertThat(post("/api/allocation/offers/" + offer + "/decline", "")).hasStatus(409).bodyJson()
                .extractingPath("$.code").isEqualTo("offer_closed");
    }

    @Test
    void acceptingWithoutABodyKeepsTheRecommendation() {
        UUID offer = offerAfterOnboarding();
        assertThat(mvc.post().uri("/api/allocation/offers/" + offer + "/accept").with(TestUsers.signedIn(userId))).hasStatusOk();
        assertThat(allocations.current(userId)).isPresent();
    }

    @Test
    void changingWhileAccepting() {
        UUID offer = offerAfterOnboarding();

        assertThat(post("/api/allocation/offers/" + offer + "/accept", "{\"focusAreas\": [\"calm\", \"connect\"]}"))
                .hasStatusOk().bodyJson().extractingPath("$.current.focusAreas").asArray().containsExactly("connect", "calm");

        assertThat(store.newest(userId).orElseThrow().offerStatus()).isEqualTo(OfferStatus.CHANGED);
        assertThat(fakes.tracked).contains(userId + " allocation_accepted", userId + " allocation_changed");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"focusAreas\": []}", "{\"focusAreas\": [\"move\", \"connect\", \"calm\"]}",
            "{\"focusAreas\": [null]}", "{\"focusAreas\": [\"sleep\"]}", "{\"plan\": \"other\"}"})
    void refusesAnImpossibleChange(String body) {
        assertThat(post("/api/allocation/offers/" + offerAfterOnboarding() + "/accept", body)).hasStatus(400);
        assertThat(allocations.current(userId)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"calm", "core_only"})
    void refusesAPlanThatIsNotOnOffer(String plan) {
        assertThat(post("/api/allocation/offers/" + offerAfterOnboarding() + "/accept", "{\"plan\": \"" + plan + "\"}"))
                .hasStatus(422).bodyJson().extractingPath("$.code").isEqualTo("invalid_plan");
        assertThat(allocations.current(userId)).isEmpty();
    }

    @Test
    void decliningTheFirstOfferLeavesTheCoreFeaturesAndAPlanCanBeChosenLater() {
        UUID offer = offerAfterOnboarding();

        assertThat(post("/api/allocation/offers/" + offer + "/decline", "")).hasStatusOk().bodyJson()
                .extractingPath("$.current.plan").isEqualTo("core_only");
        assertThat(post("/api/allocation/offers/" + offer + "/decline", "")).hasStatusOk();
        assertThat(allocations.current(userId).orElseThrow().acceptedAt()).isNull();
        assertThat(allocations.current(userId).orElseThrow().sessionsPerWeek()).isZero();
        assertThat(fakes.planChangesOf(userId)).hasSize(1);
        assertThat(post("/api/allocation/offers/" + offer + "/accept", "{}")).hasStatus(409);

        assertThat(put("/api/allocation/current", "{\"plan\": \"flexible\"}")).hasStatusOk().bodyJson()
                .isLenientlyEqualTo("{\"current\": {\"plan\": \"flexible\", \"focusAreas\": [\"move\"], \"sessionsPerWeek\": 3}}");
        assertThat(allocations.current(userId).orElseThrow().acceptedAt()).isNotNull();
    }

    @Test
    void someoneElsesOfferDoesNotExist() {
        UUID offer = offerAfterOnboarding();
        UUID stranger = TestUsers.create(jdbc);
        fakes.people.put(stranger, Person.average());

        for (String answer : List.of("accept", "decline")) {
            assertThat(send(stranger, HttpMethod.POST, "/api/allocation/offers/" + offer + "/" + answer, "{}")).hasStatus(404)
                    .bodyJson().extractingPath("$.code").isEqualTo("not_found");
        }
        assertThat(store.newest(userId).orElseThrow().offerStatus()).isEqualTo(OfferStatus.OPEN);
        assertThat(mvc.get().uri("/api/allocation")).hasStatus(401);
    }

    @Test
    void twoAcceptsAtOnceGiveOnePlan() throws Exception {
        for (int round = 0; round < 5; round++) {
            newUser();
            UUID offer = offerAfterOnboarding();
            List<MvcTestResult> answers = atOnce(
                    () -> post("/api/allocation/offers/" + offer + "/accept", "{\"focusAreas\": [\"calm\"]}"),
                    () -> post("/api/allocation/offers/" + offer + "/accept", "{\"focusAreas\": [\"connect\"]}"));

            assertThat(answers).allSatisfy(answer -> assertThat(answer).hasStatusOk());
            assertThat(store.allChoices(userId)).hasSize(1);
            assertThat(fakes.planChangesOf(userId)).hasSize(1);
            FocusArea chosen = allocations.current(userId).orElseThrow().focusAreas().getFirst();
            assertThat(answers).allSatisfy(answer -> assertThat(answer).bodyJson().extractingPath("$.current.focusAreas[0]")
                    .isEqualTo(chosen.name().toLowerCase()));
        }
    }

    @Test
    void anAcceptAndADeclineAtOnceEndInOneAnswer() throws Exception {
        for (int round = 0; round < 5; round++) {
            newUser();
            UUID offer = offerAfterOnboarding();
            List<MvcTestResult> answers = atOnce(() -> post("/api/allocation/offers/" + offer + "/accept", "{}"),
                    () -> post("/api/allocation/offers/" + offer + "/decline", ""));

            assertThat(answers).extracting(answer -> answer.getResponse().getStatus()).containsExactlyInAnyOrder(200, 409);
            assertThat(store.allChoices(userId)).hasSize(1);
        }
    }

    @Test
    void finishingOnboardingTwiceOrTwiceAtOnceGivesOneOffer() throws Exception {
        atOnce(() -> complete(Occasion.ONBOARDING), () -> complete(Occasion.ONBOARDING));
        accept(openOffer());
        complete(Occasion.ONBOARDING);

        assertThat(store.all(userId)).hasSize(1);
        assertThat(store.openOffer(userId)).isEmpty();
    }

    @Test
    void theOfferIsPartOfTheTransactionThatFinishesTheQuestionnaires() {
        transactions.executeWithoutResult(transaction -> {
            events.publishEvent(new SetCompleted(userId, Occasion.ONBOARDING));
            transaction.setRollbackOnly();
        });
        assertThat(store.all(userId)).isEmpty();
        assertThatThrownBy(() -> events.publishEvent(new SetCompleted(userId, Occasion.ONBOARDING)))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void reassessmentWithTheSameResultAsksNothingButUpdatesTheDetails() {
        accept(offerAfterOnboarding());
        afterDays(28);
        fakes.people.put(userId, LOW_ACTIVITY.with(PSS10, 30).with(PERCEIVED_FITNESS, 3));
        complete(Occasion.WEEK_4);

        assertThat(get("/api/allocation")).bodyJson().extractingPath("$.offer").isNull();
        assertThat(store.all(userId)).hasSize(2);
        Allocation current = allocations.current(userId).orElseThrow();
        assertThat(store.newest(userId).orElseThrow().result().need()).isEqualTo(Need.ELEVATED);
        assertThat(current.breathing()).isEqualTo(Allocation.Breathing.RESONANCE);
        assertThat(fakes.planChangesOf(userId)).hasSize(1);
    }

    @Test
    void aDifferentResultIsOfferedAndThePlanWaitsForTheAnswer() {
        accept(offerAfterOnboarding());
        reassess(Occasion.WEEK_4, 28, Person.average().with(LONELINESS, 7));

        MvcTestResult result = get("/api/allocation");
        assertThat(result).bodyJson().isLenientlyEqualTo("""
                {"offer": {"reason": "reassessment", "focusAreas": ["connect"]}, "current": {"focusAreas": ["move"]}}""");
        assertThat(result).bodyJson().extractingPath("$.offer.why[0]").asString().contains("latest answers");
        assertThat(store.newest(userId).orElseThrow().rules().getFirst().rule()).isEqualTo("R12");
        assertThat(fakes.tracked).contains(userId + " reallocation_offered");

        accept(openOffer());
        assertThat(get("/api/allocation")).bodyJson().isLenientlyEqualTo("""
                {"offer": null, "current": {"focusAreas": ["connect"], "since": "2026-02-02"}}""");
    }

    @Test
    void decliningAReassessmentKeepsThePlan() {
        accept(offerAfterOnboarding());
        reassess(Occasion.WEEK_4, 28, Person.average());

        assertThat(post("/api/allocation/offers/" + openOffer() + "/decline", "")).hasStatusOk().bodyJson()
                .isLenientlyEqualTo("{\"current\": {\"plan\": \"flexible\", \"focusAreas\": [\"move\"]}}");
        assertThat(fakes.planChangesOf(userId)).hasSize(1);
    }

    @Test
    void weeksFourAndEightLeadToAnOfferHoweverLateTheLastOneWasDeclined() {
        assertThat(post("/api/allocation/offers/" + offerAfterOnboarding() + "/decline", "")).hasStatusOk();

        // Week 4 answered three days late, so week 8 follows after 25 days.
        reassess(Occasion.WEEK_4, 31, LOW_ACTIVITY);
        assertThat(post("/api/allocation/offers/" + openOffer() + "/decline", "")).hasStatusOk();
        reassess(Occasion.WEEK_8, 25, LOW_ACTIVITY);
        assertThat(store.openOffer(userId)).isPresent();
    }

    @Test
    void doesNotRepeatARecommendationTheUserHasChanged() {
        assertThat(post("/api/allocation/offers/" + offerAfterOnboarding() + "/accept", "{\"focusAreas\": [\"calm\"]}")).hasStatusOk();
        reassess(Occasion.WEEK_4, 28, LOW_ACTIVITY);
        assertThat(store.openOffer(userId)).isEmpty();
    }

    @Test
    void anUnansweredOfferIsReplacedOnlyByADifferentOne() {
        UUID first = offerAfterOnboarding();
        reassess(Occasion.WEEK_4, 28, LOW_ACTIVITY);
        assertThat(openOffer()).isEqualTo(first);

        reassess(Occasion.WEEK_8, 28, Person.average());
        assertThat(openOffer()).isNotEqualTo(first);
        assertThat(get("/api/allocation")).bodyJson().extractingPath("$.offer.reason").isEqualTo("first");
        assertThat(post("/api/allocation/offers/" + first + "/accept", "{}")).hasStatus(409).bodyJson()
                .extractingPath("$.code").isEqualTo("offer_closed");
    }

    @Test
    void theMonthlyQuestionnaireChangesNothingWithoutACalmProgramme() {
        accept(offerAfterOnboarding());
        reassess(Occasion.MONTHLY, 84, Person.average().with(PSS10, 40));
        assertThat(store.all(userId)).hasSize(1);
    }

    @Test
    void withTheCalmProgrammeOfferedItCanBeRecommendedChosenAndLeft() {
        AllocationService service = serviceThatOffersTheProgrammes();
        fakes.people.put(userId, Person.suitedToCalm().with(STICSA_TRAIT, 40).with(LIFE_MONEY, 8));

        AllocationService.Offer offer = transactions.execute(transaction -> {
            service.decide(new SetCompleted(userId, Occasion.ONBOARDING));
            return service.overview(userId).offer();
        });
        assertThat(offer.plan()).isEqualTo(Plan.CALM);
        assertThat(offer.calm()).isEqualTo(new AllocationService.Calm(Pace.GENTLER));
        assertThat(offer.sessionsPerWeek()).isEqualTo(3);

        assertThat(service.accept(userId, offer.id(), null, null).plan()).isEqualTo(Plan.CALM);
        assertThat(store.newest(userId).orElseThrow().result().addOnAreas()).containsExactly(LifeArea.MONEY);
        assertThat(service.change(userId, null, null, Pace.STANDARD).sessionsPerWeek()).isEqualTo(5);

        // Perceived stress moves by less than five points, then by more (R12).
        decide(service, Occasion.MONTHLY, Person.suitedToCalm().with(PSS10, 26));
        assertThat(store.all(userId)).hasSize(1);
        decide(service, Occasion.MONTHLY, Person.suitedToCalm().with(PSS10, 25));
        assertThat(store.openOffer(userId).orElseThrow().result().recommended().plan()).isEqualTo(Plan.FLEXIBLE);
        assertThat(service.current(userId).orElseThrow().plan()).isEqualTo(Plan.CALM);
    }

    @Test
    void changingThePlanInSettings() {
        assertThat(put("/api/allocation/current", "{\"plan\": \"core_only\"}")).hasStatus(409).bodyJson()
                .extractingPath("$.code").isEqualTo("no_plan_yet");
        accept(offerAfterOnboarding());

        assertThat(put("/api/allocation/current", "{\"focusAreas\": [\"connect\"], \"pace\": \"gentler\"}")).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("{\"current\": {\"focusAreas\": [\"connect\"], \"pace\": \"gentler\"}}");
        assertThat(put("/api/allocation/current", "{\"focusAreas\": [\"connect\"]}")).hasStatusOk();
        assertThat(fakes.planChangesOf(userId)).hasSize(2);

        assertThat(put("/api/allocation/current", "{\"plan\": \"calm\"}")).hasStatus(422);
        assertThat(put("/api/allocation/current", "{\"focusAreas\": []}")).hasStatus(400);
        assertThat(put("/api/allocation/current", "{\"plan\": \"core_only\"}")).hasStatusOk();
        assertThat(allocations.current(userId).orElseThrow().plan()).isEqualTo(Plan.CORE_ONLY);
        assertThat(fakes.tracked).contains(userId + " tier_changed");
    }

    @Test
    void choosingWhatIsOnOfferInSettingsAnswersTheOffer() {
        accept(offerAfterOnboarding());
        reassess(Occasion.WEEK_4, 28, Person.average());
        assertThat(put("/api/allocation/current", "{\"focusAreas\": [\"calm\"]}")).hasStatusOk();
        assertThat(store.openOffer(userId)).isEmpty();
    }

    @Test
    void aNewTimeCommitmentCountsAtOnce() {
        accept(offerAfterOnboarding());
        fakes.people.put(userId, LOW_ACTIVITY.withTime(2, 15));

        assertThat(get("/api/allocation")).bodyJson().isLenientlyEqualTo("{\"current\": {\"sessionsPerWeek\": 2, \"minutesPerDay\": 15}}");
        assertThat(allocations.current(userId).orElseThrow().sessionsPerWeek()).isEqualTo(2);
    }

    @Test
    void thePaceFollowsTheTimeCommitmentAndTheOtherModulesHearOfIt() {
        accept(offerAfterOnboarding());
        assertThat(changeTime(LOW_ACTIVITY.withTime(3, 30)).pace()).isEqualTo(Pace.GENTLER);
        assertThat(get("/api/allocation")).bodyJson().extractingPath("$.current.pace").isEqualTo("gentler");

        // The new focus is chosen at the pace of today, not at that of the first offer.
        assertThat(put("/api/allocation/current", "{\"focusAreas\": [\"calm\"]}")).hasStatusOk();
        assertThat(allocations.current(userId).orElseThrow().pace()).isEqualTo(Pace.GENTLER);
        assertThat(changeTime(LOW_ACTIVITY.withTime(4, 30)).pace()).isEqualTo(Pace.STANDARD);
    }

    @Test
    void moreDaysDoNotEndTheGentlerPaceOfSomeoneItSuits() {
        fakes.people.put(userId, LOW_ACTIVITY.with(STICSA_TRAIT, 40).withTime(3, 30));
        accept(offerAfterOnboarding());
        assertThat(changeTime(LOW_ACTIVITY.with(STICSA_TRAIT, 40).withTime(6, 30)).pace()).isEqualTo(Pace.GENTLER);
    }

    @Test
    void anOfferAnsweredAfterTheTimeHasChangedHasTheRightPace() {
        UUID offer = offerAfterOnboarding();
        transactions.executeWithoutResult(transaction -> {
            fakes.people.put(userId, LOW_ACTIVITY.withTime(2, 30));
            events.publishEvent(new Accounts.TimeCommitmentChanged(userId));
        });
        assertThat(fakes.planChangesOf(userId)).as("no plan yet").isEmpty();
        accept(offer);
        assertThat(allocations.current(userId).orElseThrow().pace()).isEqualTo(Pace.GENTLER);
    }

    /** What the account module does when the user saves another time in the settings. */
    private Allocation changeTime(Person person) {
        fakes.people.put(userId, person);
        transactions.executeWithoutResult(transaction -> events.publishEvent(new Accounts.TimeCommitmentChanged(userId)));
        return fakes.planChangesOf(userId).getLast().allocation();
    }

    @Test
    void highDailyStressIsReadAfresh() {
        accept(offerAfterOnboarding());
        LocalDate today = fakes.today(userId);
        fakes.stressOn.put(today, 8);
        assertThat(allocations.current(userId).orElseThrow().recommendedFor()).contains(Condition.HIGH_DAILY_STRESS);
        fakes.stressOn.put(today, 3);
        assertThat(allocations.current(userId).orElseThrow().recommendedFor()).doesNotContain(Condition.HIGH_DAILY_STRESS);
    }

    @Test
    void comparesTheLastFourteenDaysOfStressWithTheFourteenBefore() {
        LocalDate today = fakes.today(userId);
        fakes.stressOn.putAll(Map.of(today, 2, today.minusDays(13), 4, today.minusDays(14), 6, today.minusDays(27), 8,
                today.minusDays(28), 10));
        complete(Occasion.ONBOARDING);

        Inputs inputs = store.newest(userId).orElseThrow().inputs();
        assertThat(inputs.dailyStress()).isEqualTo(3);
        assertThat(inputs.dailyStressBefore()).isEqualTo(7);
    }

    @Test
    void theWaitAfterADeclineIsCountedInTheUsersTimeZone() {
        clock.set(Instant.parse("2026-06-01T23:30:00Z")); // 2 June in London
        assertThat(post("/api/allocation/offers/" + offerAfterOnboarding() + "/decline", "")).bodyJson()
                .extractingPath("$.current.since").isEqualTo("2026-06-02");

        AllocationService service = serviceThatOffersTheProgrammes();
        clock.set(Instant.parse("2026-06-29T22:59:00Z")); // 27 days later there, although 28 in UTC
        decide(service, Occasion.MONTHLY, LOW_ACTIVITY.with(PSS10, 20));
        assertThat(store.openOffer(userId)).isEmpty();
        clock.set(Instant.parse("2026-06-29T23:00:00Z"));
        decide(service, Occasion.MONTHLY, LOW_ACTIVITY.with(PSS10, 10));
        assertThat(store.openOffer(userId)).isPresent();
    }

    @Test
    void acceptingANewFocusAreaKeepsThePaceTheUserChose() {
        accept(offerAfterOnboarding());
        assertThat(put("/api/allocation/current", "{\"pace\": \"gentler\"}")).hasStatusOk();
        reassess(Occasion.WEEK_4, 28, Person.average());

        // The offer doesn't mention a pace, so accepting it can't change one
        accept(openOffer());
        assertThat(get("/api/allocation")).bodyJson().isLenientlyEqualTo("""
                {"current": {"focusAreas": ["calm"], "pace": "gentler"}}""");
        assertThat(store.newest(userId).orElseThrow().offerStatus()).isEqualTo(OfferStatus.ACCEPTED);
    }

    @Test
    void textsAreNeutralUntilThereIsAProfile() {
        fakes.people.put(userId, LOW_ACTIVITY.with(NEUROTICISM, 15).with(CONSCIENTIOUSNESS, 9));
        String neutral = "Ready for your check-in? It takes a few seconds.";
        assertThat(get("/api/copy")).hasStatusOk().bodyJson().extractingPath("$['reminder.daily']").isEqualTo(neutral);

        complete(Occasion.ONBOARDING);
        assertThat(get("/api/copy")).bodyJson().extractingPath("$['reminder.daily']").asString().contains("your own pace");
        assertThat(get("/api/copy")).bodyJson().extractingPath("$['activity.skipped']").asString().startsWith("No problem");
    }

    @Test
    void exportsAndDeletesEverything() {
        accept(offerAfterOnboarding());
        assertThat(json.writeValueAsString(personalData.export(userId))).contains("\"active_days\":1", "\"R08\"", "\"accepted\"", "\"accept\"");

        personalData.delete(userId);
        personalData.delete(userId);
        for (String table : personalData.tables()) {
            assertThat(jdbc.sql("SELECT COUNT(*) FROM " + table + " WHERE user_id = ?")
                    .param(Uuids.toBytes(userId)).query(Integer.class).single()).isZero();
        }
    }

    private Void complete(Occasion occasion) {
        transactions.executeWithoutResult(transaction -> events.publishEvent(new SetCompleted(userId, occasion)));
        return null;
    }

    /** The release switch is off, so this puts the service together by hand with the switch on. */
    private AllocationService serviceThatOffersTheProgrammes() {
        Release release = mock();
        when(release.offered()).thenReturn(new Release.Offered(true, true, false));
        return new AllocationService(store, rules, texts, fakes, accounts, fakes, release, Person.FILES, fakes, events, clock);
    }

    private void decide(AllocationService service, Occasion occasion, Person person) {
        fakes.people.put(userId, person);
        transactions.executeWithoutResult(transaction -> service.decide(new SetCompleted(userId, occasion)));
    }

    private void reassess(Occasion occasion, int daysLater, Person person) {
        afterDays(daysLater);
        fakes.people.put(userId, person);
        complete(occasion);
    }

    private void afterDays(int days) {
        clock.advance(Duration.ofDays(days));
    }

    private UUID offerAfterOnboarding() {
        complete(Occasion.ONBOARDING);
        return openOffer();
    }

    private UUID openOffer() {
        MvcTestResult result = get("/api/allocation");
        try {
            return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.offer.id"));
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private void accept(UUID offer) {
        assertThat(post("/api/allocation/offers/" + offer + "/accept", "{}")).hasStatusOk();
    }

    private MvcTestResult get(String uri) {
        return mvc.get().uri(uri).with(TestUsers.signedIn(userId)).exchange();
    }

    private MvcTestResult post(String uri, String body) {
        return send(userId, HttpMethod.POST, uri, body);
    }

    private MvcTestResult put(String uri, String body) {
        return send(userId, HttpMethod.PUT, uri, body);
    }

    private MvcTestResult send(UUID user, HttpMethod method, String uri, String body) {
        return mvc.method(method).uri(uri).contentType(MediaType.APPLICATION_JSON).content(body)
                .with(TestUsers.signedIn(user)).exchange();
    }

    private static <T> List<T> atOnce(Callable<T> first, Callable<T> second) throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            List<Future<T>> results = List.of(first, second).stream().map(task -> threads.submit(() -> {
                start.await();
                return task.call();
            })).toList();
            return Arrays.asList(results.get(0).get(), results.get(1).get());
        }
    }
}
