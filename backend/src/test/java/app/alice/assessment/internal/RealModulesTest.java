package app.alice.assessment.internal;

import java.sql.Connection;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import app.alice.BackendTest;
import app.alice.TestUsers;
import app.alice.checkin.MovableClock;
import app.alice.common.Uuids;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeout;

/** Needs the safety, account and analytics modules. */
@BackendTest
@Import(MovableClock.class)
class RealModulesTest {

    @Autowired
    MockMvcTester mvc;
    @Autowired
    JdbcClient db;
    @Autowired
    JsonMapper json;
    @Autowired
    MovableClock.Settable clock;
    @Autowired
    HikariDataSource pool;

    private UUID user;

    @BeforeEach
    void setUp() {
        clock.set("2026-01-20T23:59:50Z");
        user = TestUsers.create(db);
    }

    @Test
    void aWholeOnboardingWithRealSafetyEventsAndAnalytics() throws Exception {
        String next = reply(get("/api/assessments/due")).at("/next").asString();
        while (next != null) {
            Questionnaire questionnaire = RealConfig.QUESTIONNAIRES.get(next);
            Map<String, Integer> answers = ScoringTest.answers(questionnaire, number -> questionnaire.scale().highest());
            JsonNode first = reply(complete(next, answers));
            assertThat(reply(complete(next, answers))).as(next).isEqualTo(first);
            assertThat(first.at("/safety/trigger").asStringOpt().orElse("")).as(next)
                    .isEqualTo(next.equals("sticsa_trait") ? "s3" : next.equals("safety_question") ? "s1" : "");
            next = first.at("/next").asStringOpt().orElse(null);
        }
        assertThat(count("safety_event WHERE user_id = ?")).isEqualTo(2);
        assertThat(count("analytics_event WHERE user_id = ? AND name = 'measure_completed'")).isEqualTo(9);
        assertThat(count("analytics_event WHERE user_id = ? AND name = 'onboarding_completed'")).isEqualTo(1);
    }

    /** One that did could wait for the second for ever, once enough others hold their first and wait too. */
    @Test
    void noStepUpToTheFirstWeekNeedsTwoDatabaseConnectionsAtOnce() throws Exception {
        List<Connection> taken = new ArrayList<>();
        try {
            while (taken.size() < pool.getMaximumPoolSize() - 1) {
                taken.add(pool.getConnection());
            }
            String next = reply(get("/api/assessments/due")).at("/next").asString();
            while (next != null) {
                Questionnaire questionnaire = RealConfig.QUESTIONNAIRES.get(next);
                next = reply(complete(next, ScoringTest.answers(questionnaire, number -> questionnaire.scale().lowest())))
                        .at("/next").asStringOpt().orElse(null);
            }
            // A request gives up on a second connection after 30 seconds and may still answer 200.
            assertTimeout(Duration.ofSeconds(20), () -> {
                String offer = reply(get("/api/allocation")).at("/offer/id").asString();
                reply(send(HttpMethod.POST, "/api/allocation/offers/" + offer + "/accept", Map.of("focusAreas", List.of("calm"))));
                reply(send(HttpMethod.PUT, "/api/allocation/current", Map.of("focusAreas", List.of("move"))));
                assertThat(reply(get("/api/plan/week")).at("/status").asString()).isEqualTo("active");
                reply(send(HttpMethod.PUT, "/api/profile", Map.of("daysPerWeek", 5, "minutesPerDay", 15)));
            });
        } finally {
            for (Connection connection : taken) {
                connection.close();
            }
        }
    }

    @Test
    void fourSimultaneousYesAnswersMakeOneSafetyEvent() throws Exception {
        try (var threads = Executors.newFixedThreadPool(4)) {
            Callable<JsonNode> yes = () -> reply(complete("safety_question", new HashMap<>(Map.of("q1", 1))));
            for (var each : threads.invokeAll(List.of(yes, yes, yes, yes))) {
                assertThat(each.get().at("/safety/trigger").asString()).isEqualTo("s1");
            }
        }
        assertThat(count("safety_event WHERE user_id = ?")).isEqualTo(1);
        assertThat(count("questionnaire_response WHERE user_id = ?")).isEqualTo(1);
    }

    @Test
    void aYesIsOnRecordEvenWhenThePlanCannotBeWorkedOut() throws Exception {
        String next = reply(get("/api/assessments/due")).at("/next").asString();
        while (!next.equals("safety_question")) {
            Questionnaire questionnaire = RealConfig.QUESTIONNAIRES.get(next);
            next = reply(complete(next, ScoringTest.answers(questionnaire, number -> questionnaire.scale().lowest()))).at("/next").asString();
        }
        db.sql("DELETE FROM questionnaire_score WHERE user_id = ?").param(Uuids.toBytes(user)).update();

        assertThat(complete("safety_question", Map.of("q1", 1))).hasStatus(500);

        assertThat(count("safety_event WHERE user_id = ? AND trigger_id = 's1'")).isEqualTo(1);
        assertThat(count("allocation WHERE user_id = ?")).isZero();

        complete("safety_question", Map.of("q1", 1));
        assertThat(count("safety_event WHERE user_id = ? AND trigger_id = 's1'")).as("tried again").isEqualTo(1);
        clock.forward(Duration.ofDays(4));
        complete("safety_question", Map.of("q1", 1));
        assertThat(count("safety_event WHERE user_id = ? AND trigger_id = 's1'")).as("answered again").isEqualTo(2);
    }

    @Test
    void requestsRepeatedAfterMidnightGetTheSameReplyAndLeaveOneSafetyEventEach() throws Exception {
        Map<String, Integer> anxious = ScoringTest.answers(RealConfig.QUESTIONNAIRES.get("sticsa_trait"), number -> 4);
        JsonNode trait = reply(complete("sticsa_trait", anxious));
        JsonNode yes = reply(complete("safety_question", Map.of("q1", 1)));

        clock.forward(Duration.ofSeconds(20));
        assertThat(reply(complete("sticsa_trait", anxious))).isEqualTo(trait);
        assertThat(reply(complete("safety_question", Map.of("q1", 1)))).isEqualTo(yes);

        assertThat(count("safety_event WHERE user_id = ? AND trigger_id = 's3'")).isEqualTo(1);
        assertThat(count("safety_event WHERE user_id = ? AND trigger_id = 's1'")).isEqualTo(1);
    }

    /** A slow onboarding asks the question again (D-42), and then a second Yes is an event of its own. */
    @Test
    void theNextYesToTheSafetyQuestionIsRecordedToo() throws Exception {
        complete("safety_question", Map.of("q1", 1));
        clock.forward(Duration.ofDays(8));
        complete("safety_question", Map.of("q1", 1));
        complete("safety_question", Map.of("q1", 1));

        assertThat(count("safety_event WHERE user_id = ? AND trigger_id = 's1'")).isEqualTo(2);
    }

    private int count(String fromWhere) {
        return db.sql("SELECT COUNT(*) FROM " + fromWhere).param(Uuids.toBytes(user)).query(Integer.class).single();
    }

    private MvcTestResult complete(String id, Map<String, Integer> answers) {
        return send(HttpMethod.POST, "/api/assessments/questionnaires/" + id + "/complete", Map.of("answers", answers));
    }

    private MvcTestResult send(HttpMethod method, String path, Object body) {
        return mvc.method(method).uri(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))
                .with(TestUsers.signedIn(user)).exchange();
    }

    private MvcTestResult get(String path) {
        return mvc.get().uri(path).with(TestUsers.signedIn(user)).exchange();
    }

    private JsonNode reply(MvcTestResult result) throws Exception {
        assertThat(result).hasStatusOk();
        return json.readTree(result.getResponse().getContentAsString());
    }
}
