package app.alice.assessment.internal;

import java.io.UnsupportedEncodingException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import app.alice.BackendTest;
import app.alice.TestUsers;
import app.alice.account.Accounts;
import app.alice.account.Profile;
import app.alice.analytics.Analytics;
import app.alice.assessment.Assessments;
import app.alice.assessment.Assessments.Occasion;
import app.alice.assessment.Assessments.SetCompleted;
import app.alice.assessment.ScoreKey;
import app.alice.common.Job;
import app.alice.common.Uuids;
import app.alice.safety.Safety;
import app.alice.safety.SafetyNotice;
import app.alice.safety.Trigger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@BackendTest
@Import({AssessmentApiTest.Neighbours.class, AssessmentApiTest.CompletedSets.class})
class AssessmentApiTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/London");
    private static final Instant START = Instant.parse("2026-03-01T10:00:00Z");
    private static final List<String> ONBOARDING = List.of("active_days", "fitness", "loneliness", "pss10", "sticsa_state",
            "sticsa_trait", "mini_ipip", "ryff42", "safety_question");
    private static final SafetyNotice S1 = new SafetyNotice(Trigger.S1, SafetyNotice.Display.SCREEN);
    private static final SafetyNotice S3 = new SafetyNotice(Trigger.S3, SafetyNotice.Display.SCREEN);

    @Autowired
    MockMvcTester mvc;
    @Autowired
    JdbcClient db;
    @Autowired
    JsonMapper json;
    @Autowired
    Assessments assessments;
    @Autowired
    AssessmentStore store;
    @Autowired
    AssessmentData data;
    @Autowired
    Rescoring rescoring;
    @Autowired
    AnswerPurge answerPurge;
    @Autowired
    DraftPurge draftPurge;
    @Autowired
    WordingCheck wordingCheck;
    @Autowired
    CompletedSets completedSets;

    @Autowired
    Accounts accounts;
    @Autowired
    Safety safety;
    @Autowired
    Analytics analytics;
    @Autowired
    Clock clock;

    private volatile Instant now = START;
    private UUID user;

    @BeforeEach
    void setUp() {
        reset(accounts, safety, analytics, clock);
        when(clock.instant()).thenAnswer(call -> now);
        when(accounts.today(any())).thenAnswer(call -> LocalDate.ofInstant(now, ZONE));
        when(accounts.get(any())).thenAnswer(call -> new Accounts.Account(call.getArgument(0), START.minusSeconds(120), ZONE,
                new Profile(1990, null, null, null, null, null)));
        when(safety.safetyQuestionAnsweredYes(any(), any())).thenReturn(S1);
        when(safety.afterTraitAnxiety(any(), any(), anyInt()))
                .thenAnswer(call -> (int) call.getArgument(2) >= 43 ? Optional.of(S3) : Optional.empty());
        when(safety.afterPerceivedStress(any(), any(), anyList())).thenReturn(Optional.empty());
        user = TestUsers.create(db);
    }

    @Test
    void onboardingGoesThroughEveryQuestionnaireAndAnnouncesItsEndOnce() {
        JsonNode due = body(get("/due"));
        assertThat(due.at("/occasion").asString()).isEqualTo("onboarding");
        assertThat(due.at("/next").asString()).isEqualTo("active_days");
        assertThat(due.at("/itemsTotal").asInt()).isEqualTo(1 + 1 + 3 + 10 + 21 + 21 + 20 + 42 + 1);

        for (int i = 0; i < ONBOARDING.size(); i++) {
            boolean last = i == ONBOARDING.size() - 1;
            JsonNode reply = body(complete(ONBOARDING.get(i), lowest(ONBOARDING.get(i))));
            assertThat(reply.at("/next").asStringOpt().orElse(null)).isEqualTo(last ? null : ONBOARDING.get(i + 1));
            assertThat(reply.at("/finished").asBoolean()).isEqualTo(last);
            assertThat(completedSets.of(user)).hasSize(last ? 1 : 0);
        }

        assertThat(completedSets.of(user)).containsExactly(Occasion.ONBOARDING);
        assertThat(json.readTree(text(get("/due")))).isEqualTo(json.readTree(
                "{\"occasion\":null,\"questionnaires\":[],\"itemsTotal\":0,\"itemsAnswered\":0,\"next\":null}"));
        assertThat(assessments.latestScores(user)).contains(entry(ScoreKey.PSS10, 16), entry(ScoreKey.STICSA_TRAIT, 21),
                entry(ScoreKey.ACTIVE_DAYS, 0)).hasSize(ScoreKey.values().length - 10);
        verify(safety, never()).safetyQuestionAnsweredYes(any(), any());
        verify(analytics).track(user, "onboarding_completed", Map.of("duration_s", 120L));
        verify(analytics, times(ONBOARDING.size())).track(eq(user), eq("measure_completed"), any());
    }

    @Test
    void showsAQuestionnaireAsTheContractSaysAndNeverTheLicensedWording() {
        JsonNode pss10 = body(get("/questionnaires/pss10"));

        assertThat(pss10.propertyNames()).containsExactlyInAnyOrder("id", "version", "title", "instruction", "recall",
                "draftWording", "items", "scale", "answers", "expiresAt");
        assertThat(pss10.at("/draftWording").asBoolean()).isTrue();
        assertThat(pss10.at("/items").size()).isEqualTo(10);
        assertThat(pss10.at("/items/2")).isEqualTo(json.readTree("{\"id\":\"q3\",\"text\":\"Feeling tense\"}"));
        assertThat(pss10.at("/scale/type").asString()).isEqualTo("choice");
        assertThat(pss10.at("/scale/options/1")).isEqualTo(json.readTree("{\"value\":1,\"label\":\"Almost never\"}"));
        assertThat(pss10.at("/answers").isEmpty()).isTrue();
        assertThat(pss10.at("/expiresAt").isNull()).isTrue();
        assertThat(body(get("/questionnaires/fitness")).at("/scale")).isEqualTo(json.readTree(
                "{\"type\":\"slider\",\"min\":1,\"max\":7,\"minLabel\":\"Not fit at all\",\"maxLabel\":\"Very fit\"}"));
        assertThat(body(get("/questionnaires/safety_question")).at("/scale")).isEqualTo(json.readTree("{\"type\":\"yes_no\"}"));
    }

    @Test
    void resumesWithin24HoursAndStartsAgainAfterThat() {
        JsonNode saved = body(save("pss10", Map.of("q1", 3, "q2", 1)));
        assertThat(saved.at("/answered").asInt()).isEqualTo(2);
        assertThat(saved.at("/expiresAt").asString()).isEqualTo("2026-03-02T10:00:00Z");

        now = START.plus(Duration.ofHours(23));
        saved = body(save("pss10", Map.of("q2", 2, "q3", 4)));
        assertThat(saved.at("/answered").asInt()).isEqualTo(3);
        assertThat(saved.at("/expiresAt").asString()).as("counts from the first answer").isEqualTo("2026-03-02T10:00:00Z");
        assertThat(body(get("/questionnaires/pss10")).at("/answers")).isEqualTo(json.readTree("{\"q1\":3,\"q2\":2,\"q3\":4}"));
        assertThat(progressOf("pss10").at("/status").asString()).isEqualTo("in_progress");
        assertThat(progressOf("pss10").at("/answered").asInt()).isEqualTo(3);

        now = START.plus(Duration.ofHours(24));
        assertThat(body(get("/questionnaires/pss10")).at("/answers").isEmpty()).isTrue();
        assertThat(progressOf("pss10").at("/status").asString()).isEqualTo("not_started");
        assertThat(body(save("pss10", Map.of("q9", 0))).at("/answered").asInt()).isEqualTo(1);
    }

    @Test
    void savedAnswersCountTowardsCompleting() {
        save("loneliness", Map.of("q1", 3, "q2", 3));
        now = START.plusSeconds(90);

        assertThat(complete("loneliness", Map.of("q2", 1, "q3", 1))).hasStatusOk();

        assertThat(assessments.latestScores(user)).containsOnly(entry(ScoreKey.LONELINESS, 5));
        assertThat(rows("questionnaire_draft")).isZero();
        verify(analytics).track(user, "measure_completed", Map.of("instrument_id", "loneliness", "duration_s", 90L));
    }

    @Test
    void missingAnswersAreNamedAndNothingIsScored() {
        MvcTestResult result = complete("loneliness", Map.of("q2", 1));

        assertThat(result).hasStatus(422);
        assertThat(body(result).at("/code").asString()).isEqualTo("unanswered");
        assertThat(body(result).at("/missing")).isEqualTo(json.readTree("[\"q1\",\"q3\"]"));
        assertThat(rows("questionnaire_response")).isZero();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            pss10    | {"answers": {"q1": 5}}    | 422
            pss10    | {"answers": {"q1": -1}}   | 422
            pss10    | {"answers": {"q11": 1}}   | 422
            pss10    | {"answers": {"q1": null}} | 422
            pss10    | {"answers": {"q1": 2.7}}  | 400
            pss10    | {"answers": {"q1": true}} | 400
            pss10    | {}                        | 400
            mcoi     | {"answers": {"q1": 1}}    | 404
            nonsense | {"answers": {"q1": 1}}    | 404
            """)
    void refusesAnswersThatMakeNoSense(String id, String body, int status) {
        assertThat(mvc.put().uri("/api/assessments/questionnaires/" + id + "/answers").contentType(MediaType.APPLICATION_JSON)
                .content(body).with(TestUsers.signedIn(user)).exchange()).hasStatus(status);
        assertThat(mvc.post().uri("/api/assessments/questionnaires/" + id + "/complete").contentType(MediaType.APPLICATION_JSON)
                .content(body).with(TestUsers.signedIn(user)).exchange()).hasStatus(status);
    }

    @Test
    void needsASignedInUserAndKeepsUsersApart() {
        assertThat(mvc.get().uri("/api/assessments/due").exchange()).hasStatus(401);
        save("pss10", Map.of("q1", 3));
        complete("active_days", Map.of("q1", 3));

        user = TestUsers.create(db);
        assertThat(body(get("/questionnaires/pss10")).at("/answers").isEmpty()).isTrue();
        assertThat(body(get("/due")).at("/next").asString()).isEqualTo("active_days");
        assertThat(assessments.latestScores(user)).isEmpty();
    }

    @Test
    void repeatingACompletionGivesTheSameReplyWithoutASecondScoreOrEvent() {
        Map<String, Integer> high = highest("sticsa_trait");
        String first = text(complete("sticsa_trait", high));
        String second = text(complete("sticsa_trait", high));
        String lowerAnswers = text(complete("sticsa_trait", lowest("sticsa_trait")));

        assertThat(json.readTree(first).at("/safety")).isEqualTo(json.readTree("{\"trigger\":\"s3\",\"display\":\"screen\"}"));
        assertThat(second).isEqualTo(first);
        assertThat(lowerAnswers).isEqualTo(first);
        assertThat(assessments.history(user, ScoreKey.STICSA_TRAIT)).containsExactly(new Assessments.DatedScore(84, START));
        verify(safety, never()).afterTraitAnxiety(eq(user), any(), eq(21));
        verify(analytics, times(1)).track(eq(user), eq("measure_completed"), any());

        // A late automatic save must not bring the finished questionnaire back.
        assertThat(body(save("sticsa_trait", Map.of("q1", 1))).at("/answered").asInt()).isEqualTo(21);
        assertThat(rows("questionnaire_draft")).isZero();
        // Tried again a day later, because the first reply never arrived.
        now = START.plus(Duration.ofDays(1));
        assertThat(text(complete("sticsa_trait", high))).isEqualTo(first);
    }

    @Test
    void aNoThatBecomesAYesAfterGoingBackIsNotMissed() {
        assertThat(body(complete("safety_question", Map.of("q1", 0))).at("/safety").isNull()).isTrue();
        verify(safety, never()).safetyQuestionAnsweredYes(any(), any());

        assertThat(body(complete("safety_question", Map.of("q1", 1))).at("/safety/trigger").asString()).isEqualTo("s1");
        verify(safety).safetyQuestionAnsweredYes(user, "safety_question:2026-03-01");
    }

    @Test
    void aYesToTheSafetyQuestionIsNeverStoredHere() {
        assertThat(body(save("safety_question", Map.of("q1", 1))).at("/answered").asInt()).isZero();
        JsonNode first = body(complete("safety_question", Map.of("q1", 1)));
        JsonNode second = body(complete("safety_question", Map.of("q1", 1)));

        assertThat(first.at("/safety")).isEqualTo(json.readTree("{\"trigger\":\"s1\",\"display\":\"screen\"}"));
        assertThat(second).isEqualTo(first);
        assertThat(rows("questionnaire_draft")).isZero();
        assertThat(rows("questionnaire_score")).isZero();
        assertThat(everythingStoredAboutTheSafetyQuestion()).isEqualTo(answeredByAnotherUser(0));
    }

    @Test
    void aSlowOnboardingAsksStateAnxietyAndTheSafetyQuestionAgain() {
        for (String id : ONBOARDING.subList(0, 7)) {
            complete(id, lowest(id));
        }
        complete("safety_question", Map.of("q1", 0));
        now = START.plus(Duration.ofDays(8));

        assertThat(body(complete("ryff42", lowest("ryff42"))).at("/next").asString()).isEqualTo("sticsa_state");
        assertThat(completedSets.of(user)).isEmpty();
        assertThat(body(complete("sticsa_state", highest("sticsa_state"))).at("/next").asString()).isEqualTo("safety_question");
        assertThat(body(complete("safety_question", Map.of("q1", 0))).at("/finished").asBoolean()).isTrue();
        assertThat(completedSets.of(user)).containsExactly(Occasion.ONBOARDING);
        assertThat(assessments.latestScores(user)).containsEntry(ScoreKey.STICSA_STATE, 84);
        assertThat(assessments.history(user, ScoreKey.STICSA_STATE)).extracting(Assessments.DatedScore::value).containsExactly(21, 84);
        assertThat(store.progress(user).clockStartedOn()).as("the day of the first PSS-10").isEqualTo("2026-03-01");
    }

    @Test
    void reassessesOnDay28AndPassesBothPss10ScoresToSafety() {
        onboard();
        now = START.plus(Duration.ofDays(27));
        assertThat(body(get("/due")).at("/occasion").isNull()).isTrue();

        now = START.plus(Duration.ofDays(28));
        when(safety.afterPerceivedStress(eq(user), any(), eq(List.of(24, 16)))).thenReturn(Optional.of(S3));
        assertThat(body(get("/due")).at("/occasion").asString()).isEqualTo("week_4");
        assertThat(body(complete("pss10", highest("pss10"))).at("/safety/trigger").asString()).isEqualTo("s3");
        for (String id : List.of("active_days", "fitness", "loneliness", "sticsa_state")) {
            complete(id, lowest(id));
        }
        assertThat(completedSets.of(user)).containsExactly(Occasion.ONBOARDING, Occasion.WEEK_4);
        assertThat(body(get("/due")).at("/occasion").isNull()).isTrue();

        // Something that isn't part of any set now, and was never answered or is long done.
        assertThat(body(save("ryff42", Map.of("q1", 1))).at("/expiresAt").isNull()).isTrue();
    }

    @Test
    void twoCompletionsAtTheSameMomentGiveOneScoreAndOneEvent() throws Exception {
        Map<String, Integer> high = highest("sticsa_trait");

        List<String> replies = atTheSameMoment(() -> text(complete("sticsa_trait", high)), 4);

        assertThat(replies).hasSize(4).containsOnly(replies.getFirst());
        assertThat(assessments.history(user, ScoreKey.STICSA_TRAIT)).hasSize(1);
    }

    @Test
    void theLastTwoQuestionnairesAtTheSameMomentFinishTheSetOnce() throws Exception {
        ONBOARDING.subList(0, 7).forEach(id -> complete(id, lowest(id)));
        List<String> lastTwo = new CopyOnWriteArrayList<>(ONBOARDING.subList(7, 9));

        List<String> replies = atTheSameMoment(() -> {
            String id = lastTwo.removeFirst();
            return text(complete(id, lowest(id)));
        }, 2);

        assertThat(replies).filteredOn(reply -> json.readTree(reply).at("/finished").asBoolean()).hasSize(1);
        assertThat(completedSets.of(user)).containsExactly(Occasion.ONBOARDING);
    }

    @Test
    void savesAtTheSameMomentLoseNoAnswer() throws Exception {
        List<Integer> numbers = new CopyOnWriteArrayList<>(List.of(1, 2, 3, 4, 5, 6));

        atTheSameMoment(() -> text(save("pss10", Map.of("q" + numbers.removeFirst(), 2))), 6);

        assertThat(body(get("/questionnaires/pss10")).at("/answers").size()).isEqualTo(6);
    }

    /** Taking back the lock row of the refused request would leave the waiting ones in a deadlock. */
    @Test
    void aRefusedFirstRequestDoesNotBreakOthersAtTheSameMoment() throws Exception {
        for (int attempt = 0; attempt < 30; attempt++) {
            user = TestUsers.create(db);
            AtomicInteger number = new AtomicInteger();
            List<Integer> statuses = atTheSameMoment(() -> {
                int n = number.incrementAndGet();
                return (n % 2 == 0 ? save("pss10", Map.of("q" + n, 2)) : complete("loneliness", Map.of())).getResponse().getStatus();
            }, 8);
            assertThat(statuses).containsOnly(200, 422);
        }
    }

    @Test
    void travellingWestAfterTheNextOccasionOpenedAsksNothingTwiceInADay() {
        onboard();
        now = START.plus(Duration.ofDays(55));
        complete("active_days", Map.of("q1", 1));
        now = START.plus(Duration.ofDays(56));
        assertThat(complete("active_days", Map.of("q1", 2))).hasStatusOk();

        when(accounts.today(any())).thenAnswer(call -> LocalDate.ofInstant(now, ZONE).minusDays(1));

        assertThat(body(get("/due")).at("/next").asString()).isEqualTo("fitness");
        assertThat(complete("active_days", Map.of("q1", 3))).hasStatusOk();
        assertThat(assessments.latestScores(user)).containsEntry(ScoreKey.ACTIVE_DAYS, 2);
    }

    @Test
    void scoresCanBeCalculatedAgainFromTheStoredAnswers() {
        onboard();
        Map<ScoreKey, Integer> scores = assessments.latestScores(user);
        db.sql("UPDATE questionnaire_score SET value = 0, version = 'old', release_id = 'old' WHERE user_id = ?")
                .param(Uuids.toBytes(user)).update();

        ONBOARDING.subList(0, 8).forEach(rescoring::rescore);

        assertThat(assessments.latestScores(user)).isEqualTo(scores);
        assertThat(db.sql("SELECT COUNT(*) FROM questionnaire_score WHERE user_id = ? AND (version = 'old' OR release_id = 'old')")
                .param(Uuids.toBytes(user)).query(Integer.class).single()).isZero();
        assertThat(db.sql("SELECT COUNT(*) FROM questionnaire_response WHERE user_id = ? AND version = '1' AND release_id = ?")
                .params(Uuids.toBytes(user), RealConfig.FILES.releaseId()).query(Integer.class).single()).isEqualTo(9);
    }

    @Test
    void rescoringRunsOnlyAsAJobAndNeedsAQuestionnaire() {
        assertThat(rescoring).isInstanceOf(Job.class).isNotInstanceOf(ApplicationRunner.class);
        assertThat(rescoring.run()).isEqualTo(1);
    }

    @Test
    void purgingRemovesOldAnswersAndExpiredDraftsButKeepsScores() {
        complete("loneliness", Map.of("q1", 1, "q2", 2, "q3", 3));
        save("pss10", Map.of("q1", 3));

        answerPurge.purgeBefore(START);
        draftPurge.purgeBefore(START.plus(Duration.ofHours(24)));
        assertThat(data.export(user).finished().getFirst().answers()).hasSize(3);
        assertThat(rows("questionnaire_draft")).isEqualTo(1);

        answerPurge.purgeBefore(START.plusMillis(1));
        draftPurge.purgeBefore(START.plus(Duration.ofHours(24)).plusMillis(1));
        assertThat(data.export(user).finished().getFirst().answers()).isEmpty();
        assertThat(assessments.latestScores(user)).containsOnly(entry(ScoreKey.LONELINESS, 6));
        assertThat(rows("questionnaire_draft")).isZero();
    }

    @Test
    void theReleaseIsBlockedWhileTheWordingOfAnAskedQuestionnaireIsMissing() {
        assertThat(wordingCheck.blockers()).hasSize(6).allMatch(blocker -> blocker.contains("alice.questionnaire-texts"))
                .anyMatch(blocker -> blocker.contains("pss10"))
                .noneMatch(blocker -> blocker.contains("vviq") || blocker.contains("mini_ipip"));
    }

    @Test
    void exportsEverythingInPlainWordsAndDeletesEverything() {
        onboard();
        UUID other = user;
        user = TestUsers.create(db);
        complete("loneliness", Map.of("q1", 1, "q2", 2, "q3", 3));
        complete("safety_question", Map.of("q1", 0));
        save("fitness", Map.of("q1", 4));

        AssessmentData.Export export = data.export(user);
        assertThat(json.writeValueAsString(export)).isNotEmpty();
        assertThat(export.finished()).hasSize(2);
        AssessmentData.Finished loneliness = export.finished().stream().filter(each -> !each.scores().isEmpty()).findFirst().orElseThrow();
        assertThat(loneliness.answers()).extracting(AssessmentData.Answer::answer)
                .containsExactly("Hardly ever or never", "Some of the time", "Often");
        assertThat(loneliness.scores()).extracting(AssessmentData.Result::name, AssessmentData.Result::value)
                .containsExactly(tuple("Loneliness", 6));
        assertThat(export.unfinished()).singleElement().satisfies(draft -> assertThat(draft.answers().getFirst().answer()).startsWith("4 ("));

        data.delete(user);
        data.delete(user);
        for (String table : data.tables()) {
            assertThat(rows(table)).as(table).isZero();
        }
        assertThat(assessments.latestScores(other)).isNotEmpty();
    }

    private void onboard() {
        ONBOARDING.forEach(id -> assertThat(complete(id, lowest(id))).hasStatusOk());
    }

    private static Map<String, Integer> lowest(String id) {
        Questionnaire questionnaire = RealConfig.QUESTIONNAIRES.get(id);
        return ScoringTest.answers(questionnaire, number -> questionnaire.scale().lowest());
    }

    private static Map<String, Integer> highest(String id) {
        Questionnaire questionnaire = RealConfig.QUESTIONNAIRES.get(id);
        return ScoringTest.answers(questionnaire, number -> questionnaire.scale().highest());
    }

    private MvcTestResult get(String path) {
        return mvc.get().uri("/api/assessments" + path).with(TestUsers.signedIn(user)).exchange();
    }

    private MvcTestResult save(String id, Map<String, Integer> answers) {
        return mvc.put().uri("/api/assessments/questionnaires/" + id + "/answers").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("answers", answers))).with(TestUsers.signedIn(user)).exchange();
    }

    private MvcTestResult complete(String id, Map<String, Integer> answers) {
        return mvc.post().uri("/api/assessments/questionnaires/" + id + "/complete").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("answers", answers))).with(TestUsers.signedIn(user)).exchange();
    }

    private JsonNode progressOf(String id) {
        return body(get("/due")).at("/questionnaires").valueStream()
                .filter(each -> each.at("/id").asString().equals(id)).findFirst().orElseThrow();
    }

    private JsonNode body(MvcTestResult result) {
        return json.readTree(text(result));
    }

    private static String text(MvcTestResult result) {
        try {
            return result.getResponse().getContentAsString();
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private int rows(String table) {
        return db.sql("SELECT COUNT(*) FROM " + table + " WHERE user_id = ?").param(Uuids.toBytes(user)).query(Integer.class).single();
    }

    /** Every column except the IDs. */
    private Map<String, Object> everythingStoredAboutTheSafetyQuestion() {
        Map<String, Object> row = db.sql("SELECT * FROM questionnaire_response WHERE user_id = ?").param(Uuids.toBytes(user))
                .query().singleRow();
        row.remove("id");
        row.remove("user_id");
        return row;
    }

    private Map<String, Object> answeredByAnotherUser(int answer) {
        user = TestUsers.create(db);
        complete("safety_question", Map.of("q1", answer));
        return everythingStoredAboutTheSafetyQuestion();
    }

    private static <T> List<T> atTheSameMoment(Callable<T> request, int times) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService threads = Executors.newFixedThreadPool(times)) {
            List<Future<T>> running = new ArrayList<>();
            for (int i = 0; i < times; i++) {
                running.add(threads.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> each : running) {
                results.add(each.get());
            }
            return results;
        }
    }

    /** Primary beans instead of {@code @MockitoBean}, which would take the real ones away from their own controllers. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Neighbours {

        @Bean
        @Primary
        Accounts mockedAccounts() {
            return mock(Accounts.class);
        }

        @Bean
        @Primary
        Safety mockedSafety() {
            return mock(Safety.class);
        }

        @Bean
        @Primary
        Analytics mockedAnalytics() {
            return mock(Analytics.class);
        }

        @Bean
        @Primary
        Clock mockedClock() {
            Clock clock = mock(Clock.class);
            when(clock.instant()).thenReturn(START);
            return clock;
        }
    }

    @TestConfiguration
    static class CompletedSets {

        private final List<SetCompleted> events = new CopyOnWriteArrayList<>();

        @EventListener
        void on(SetCompleted event) {
            events.add(event);
        }

        List<Occasion> of(UUID userId) {
            return events.stream().filter(event -> event.userId().equals(userId)).map(SetCompleted::occasion).toList();
        }
    }
}
