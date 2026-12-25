package app.alice;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import app.alice.LocalMailConfiguration.LocalMail;
import app.alice.SamplePeople.Sample;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

/** Every sample person is in the state that the page promises. */
@BackendTest
@Import(LocalTools.class)
class SamplePeopleTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    LocalMail mail;

    @Test
    void thePageHasAButtonForEveryone() throws Exception {
        String page = new Browser(mvc, mail).get("/local/people").getResponse().getContentAsString();

        for (Sample who : Sample.values()) {
            assertThat(page).contains("value=\"" + who + "\"");
        }
        assertThat(mvc.post().uri("/local/people").param("who", "JUST_JOINED")).as("What the button sends, and nothing more")
                .hasStatus(HttpStatus.SEE_OTHER);
    }

    @Test
    void someoneWhoHasJustJoined() {
        Browser browser = become(Sample.JUST_JOINED);

        assertThat(browser.get("/api/me")).bodyJson().extractingPath("$.profile.daysPerWeek").isNull();
    }

    @Test
    void someoneHalfwayThroughTheQuestionnaires() {
        Browser browser = become(Sample.HALFWAY);

        List<String> done = read(browser, "/api/assessments/due", "$.questionnaires[?(@.status == 'done')].id");
        assertThat(done).hasSize(5);
        assertThat(this.<String>read(browser, "/api/assessments/due", "$.next")).isNotNull();
    }

    @ParameterizedTest
    @CsvSource({"OFFER_CALM, calm, SOS-02", "OFFER_MOVE, move, SOS-03", "OFFER_CONNECT, connect, SOS-02",
            "OFFER_MOVE_AND_CONNECT, move+connect, SOS-02", "OFFER_ANXIOUS, calm, SOS-01", "OFFER_PROGRAMME, calm, SOS-01"})
    void someoneWhoWaitsForTheFirstPlan(Sample who, String focusAreas, String breathing) {
        Browser browser = become(who);

        assertThat(this.<String>read(browser, "/api/assessments/due", "$.next")).isNull();
        assertThat(this.<String>read(browser, "/api/allocation", "$.offer.reason")).isEqualTo("first");
        assertThat(this.<List<String>>read(browser, "/api/allocation", "$.offer.focusAreas"))
                .containsExactlyInAnyOrder(focusAreas.split("\\+"));
        assertThat(this.<Boolean>read(browser, "/api/safety/card", "$.show")).isEqualTo(who == Sample.OFFER_ANXIOUS);

        String offer = read(browser, "/api/allocation", "$.offer.id");
        assertThat(browser.post("/api/allocation/offers/" + offer + "/accept", "{}")).hasStatus2xxSuccessful();
        assertThat(this.<String>read(browser, "/api/sos", "$.suggested")).isEqualTo(breathing);
    }

    @Test
    void someoneAfterFiveDaysOfVeryHighStress() {
        Browser browser = become(Sample.HIGH_STRESS);

        assertThat(this.<Boolean>read(browser, "/api/safety/card", "$.show")).isTrue();
        assertThat(this.<List<Integer>>read(browser, "/api/checkins?days=14", "$.days[*].checkin.stress")).containsOnly(9).hasSize(5);
    }

    @Test
    void someoneThreeWeeksIn() {
        Browser browser = become(Sample.THREE_WEEKS);

        String today = read(browser, "/api/me", "$.today");
        List<Map<String, Object>> days = read(browser, "/api/checkins?days=14", "$.days[*]");
        assertThat(days).filteredOn(day -> day.get("checkin") == null).as("Two days missed, and today is still open")
                .hasSize(3).last().extracting(day -> day.get("date")).isEqualTo(today);
        // Seven, or six if they joined on a Friday: then the first week is longer and runs out of planned activities.
        assertThat(this.<List<Integer>>read(browser, "/api/history", "$.items[*].rating")).hasSizeBetween(6, 7).contains(3, 4, 5);
        List<String> doneOn = read(browser, "/api/history", "$.items[*].completedOn");
        assertThat(doneOn).last().isEqualTo(LocalDate.parse(today).minusDays(21).toString());
        assertThat(this.<String>read(browser, "/api/assessments/due", "$.next")).isNull();
        assertThat(this.<Boolean>read(browser, "/api/safety/card", "$.show")).isFalse();
    }

    @Test
    void someoneOnDay28() {
        Browser browser = become(Sample.DAY_28);

        assertThat(this.<String>read(browser, "/api/assessments/due", "$.occasion")).isEqualTo("week_4");
        assertThat(this.<Integer>read(browser, "/api/assessments/due", "$.itemsAnswered")).isZero();
        assertThat(this.<String>read(browser, "/api/plan/week", "$.status")).isEqualTo("active");
    }

    /** Only target/classes gets into the application. */
    @Test
    void theToolsAreNotPartOfTheApplication() {
        assertThat(List.of(LocalTools.class, SamplePeople.class, LocalMailConfiguration.class)).allSatisfy(tool ->
                assertThat(tool.getProtectionDomain().getCodeSource().getLocation().getPath()).endsWith("/test-classes/"));
    }

    /** As the browser of a tester does it. The answer signs it in. */
    private Browser become(Sample who) {
        Browser browser = new Browser(mvc, mail);
        assertThat(browser.post("/local/people?who=" + who, null)).hasStatus(HttpStatus.SEE_OTHER).hasHeader("Location", "/");
        return browser;
    }

    private <T> T read(Browser browser, String path, String jsonPath) {
        return Browser.read(browser.get(path), jsonPath);
    }
}
