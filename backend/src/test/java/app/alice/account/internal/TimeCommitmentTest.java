package app.alice.account.internal;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

import app.alice.BackendTest;
import app.alice.Browser;
import app.alice.TestUsers;
import app.alice.common.Uuids;
import app.alice.config.Release;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Days and minutes on their way from the settings through the plan to the programme, with the real modules. */
@BackendTest
class TimeCommitmentTest {

    @Autowired
    MockMvcTester mvc;
    @Autowired
    JdbcClient db;
    @Autowired
    TransactionTemplate transactions;

    private UUID user;

    @TestConfiguration(proxyBeanMethods = false)
    static class WithProgrammes {

        @Bean
        @Primary
        Release releaseWithProgrammes() {
            Release release = mock(Release.class);
            when(release.offered()).thenReturn(new Release.Offered(true, true, false));
            return release;
        }
    }

    @BeforeEach
    void someoneWithAnOfferForFiveDays() {
        user = TestUsers.create(db);
        saveDays(5);
        for (String next = nextQuestionnaire(); next != null; next = nextQuestionnaire()) {
            complete(next);
        }
    }

    @Test
    void aNewNumberOfDaysReachesTheProgramme() {
        chooseCalm();
        assertThat(calmSessionsPerWeek()).isEqualTo(5);
        saveDays(3);
        assertThat(calmSessionsPerWeek()).isEqualTo(3);
    }

    @Test
    void theUsageEventNamesThePaceThatTheOfferShows() {
        saveDays(3);
        send(HttpMethod.GET, "/api/allocation", null);

        assertThat(db.sql("SELECT properties ->> '$.pace' FROM analytics_event WHERE user_id = ? AND name = 'allocation_shown'")
                .param(Uuids.toBytes(user)).query(String.class).list()).containsExactly("gentler");
    }

    /** Both have to wait for the same row, so that the second one starts while the first one is still being saved. */
    @Test
    void ofTwoOverlappingSavesTheLastOneCountsEverywhere() {
        chooseCalm();
        whileLocked("SELECT user_id FROM account WHERE user_id = ? FOR UPDATE", () -> saveDays(3), () -> saveDays(5));

        assertThat(Browser.<Integer>read(send(HttpMethod.GET, "/api/me", null), "$.profile.daysPerWeek")).isEqualTo(5);
        assertThat(calmSessionsPerWeek()).isEqualTo(5);
    }

    @Test
    void savingDaysWhileLeavingTheProgrammeDoesNotResumeIt() {
        chooseCalm();
        whileLocked("SELECT user_id FROM programme_enrolment WHERE user_id = ? FOR UPDATE",
                () -> send(HttpMethod.PUT, "/api/allocation/current", "{\"plan\": \"flexible\"}"), () -> saveDays(3));

        MvcTestResult plan = send(HttpMethod.GET, "/api/allocation", null);
        assertThat(Browser.<String>read(plan, "$.current.plan")).isEqualTo("flexible");
        assertThat(Browser.<Integer>read(plan, "$.current.sessionsPerWeek")).isEqualTo(3);
        assertThat(Browser.<String>read(send(HttpMethod.GET, "/api/programmes", null), "$.calm.status")).isEqualTo("paused");
    }

    private void whileLocked(String lock, Callable<MvcTestResult> first, Callable<MvcTestResult> second) {
        try (var threads = Executors.newFixedThreadPool(2)) {
            List<Future<MvcTestResult>> requests = transactions.execute(status -> {
                db.sql(lock).param(Uuids.toBytes(user)).query((row, number) -> Uuids.read(row, "user_id")).single();
                return List.of(waiting(threads.submit(first)), waiting(threads.submit(second)));
            });
            assertThat(requests).allSatisfy(request -> assertThat(request.get()).hasStatusOk());
        }
    }

    private static Future<MvcTestResult> waiting(Future<MvcTestResult> request) {
        assertThatThrownBy(() -> request.get(1, TimeUnit.SECONDS)).isInstanceOf(TimeoutException.class);
        return request;
    }

    private MvcTestResult saveDays(int days) {
        return send(HttpMethod.PUT, "/api/profile",
                "{\"daysPerWeek\": %d, \"minutesPerDay\": 30, \"willingToFollowPlan\": true}".formatted(days));
    }

    private void chooseCalm() {
        String offer = Browser.read(send(HttpMethod.GET, "/api/allocation", null), "$.offer.id");
        send(HttpMethod.POST, "/api/allocation/offers/" + offer + "/accept", "{\"plan\": \"calm\"}");
    }

    private int calmSessionsPerWeek() {
        return Browser.<Integer>read(send(HttpMethod.GET, "/api/programmes", null), "$.calm.sessionsPerWeek");
    }

    private String nextQuestionnaire() {
        return Browser.read(send(HttpMethod.GET, "/api/assessments/due", null), "$.next");
    }

    /** With the lowest answer to everything. */
    private void complete(String questionnaire) {
        String path = "/api/assessments/questionnaires/" + questionnaire;
        MvcTestResult questions = send(HttpMethod.GET, path, null);
        Map<String, Object> scale = Browser.read(questions, "$.scale");
        int lowest = switch ((String) scale.get("type")) {
            case "choice" -> Browser.<Integer>read(questions, "$.scale.options[0].value");
            case "slider" -> (int) scale.get("min");
            default -> 0;
        };
        List<String> items = Browser.read(questions, "$.items[*].id");
        send(HttpMethod.POST, path + "/complete", items.stream().map(item -> "\"%s\": %d".formatted(item, lowest))
                .collect(Collectors.joining(", ", "{\"answers\": {", "}}")));
    }

    private MvcTestResult send(HttpMethod method, String path, String json) {
        var request = mvc.method(method).uri(path).with(TestUsers.signedIn(user));
        MvcTestResult result = (json == null ? request : request.contentType(MediaType.APPLICATION_JSON).content(json)).exchange();
        assertThat(result).as("%s %s", method, path).hasStatusOk();
        return result;
    }
}
