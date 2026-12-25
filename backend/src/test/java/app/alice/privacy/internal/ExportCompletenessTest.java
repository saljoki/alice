package app.alice.privacy.internal;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import app.alice.BackendTest;
import app.alice.Browser;
import app.alice.LocalMailConfiguration.LocalMail;
import app.alice.common.Uuids;
import app.alice.privacy.internal.Retention.Schema;
import app.alice.privacy.internal.Retention.Sensitivity;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Compares the export with every column there is (D-64). A new column fails here until it is in the export, and in
 * {@link #EXPORTED}, or in {@link #LEFT_OUT} with the reason.
 */
@BackendTest
class ExportCompletenessTest {

    /** Table and column, and where the export has it: the section and the path in its data. */
    private static final Map<String, String> EXPORTED = Map.ofEntries(
            entry("account.created_at", "account createdAt"),
            entry("account.birth_year", "account birthYear"),
            entry("account.time_zone", "account timeZone"),
            entry("account.sex", "account sex"),
            entry("account.days_per_week", "account daysPerWeek"),
            entry("account.minutes_per_day", "account minutesPerDay"),
            entry("account.willing_to_follow_plan", "account willingToFollowPlan"),
            entry("account.bmi", "account bodyMassIndex"),
            entry("account.deletion_requested_at", "account deletionRequestedAt"),
            entry("profile_change.changed_at", "account replacedAnswers[*].replacedAt"),
            entry("profile_change.sex", "account replacedAnswers[*].sex"),
            entry("profile_change.days_per_week", "account replacedAnswers[*].daysPerWeek"),
            entry("profile_change.minutes_per_day", "account replacedAnswers[*].minutesPerDay"),
            entry("profile_change.willing_to_follow_plan", "account replacedAnswers[*].willingToFollowPlan"),
            entry("account_identity.email", "identity email"),
            entry("account_identity.created_at", "identity signedUpAt"),
            entry("account_identity.last_active_at", "identity lastActiveAt"),
            entry("one_time_code.email", "identity newEmailToConfirm"),
            entry("user_session.authenticated_at", "identity openSessions[*].signedInAt"),
            entry("user_session.last_used_at", "identity openSessions[*].lastUsedAt"),
            entry("consent_entry.type", "identity consentDecisions[*].type"),
            entry("consent_entry.given", "identity consentDecisions[*].given"),
            entry("consent_entry.wording_version", "identity consentDecisions[*].wordingVersion"),
            entry("consent_entry.channel", "identity consentDecisions[*].channel"),
            entry("consent_entry.decided_at", "identity consentDecisions[*].decidedAt"),
            entry("checkin.checkin_date", "checkins days[*].date"),
            entry("checkin.stress", "checkins days[*].stress"),
            entry("checkin.mood", "checkins days[*].mood"),
            entry("checkin.recorded_at", "checkins days[*].recordedAt"),
            entry("checkin.saved_at", "checkins days[*].savedAt"),
            entry("checkin_week.week_start", "checkins weeklyAverages[*].weekStart"),
            entry("checkin_week.checkins", "checkins weeklyAverages[*].checkins"),
            entry("checkin_week.average_stress", "checkins weeklyAverages[*].averageStress"),
            entry("checkin_week.average_mood", "checkins weeklyAverages[*].averageMood"),
            entry("safety_event.trigger_id", "safety_events [*].trigger"),
            entry("safety_event.occurred_at", "safety_events [*].occurredAt"),
            entry("safety_event.recorded_at", "safety_events [*].recordedAt"),
            entry("safety_event.shown", "safety_events [*].shown"),
            entry("safety_event.opened_from", "safety_events [*].openedFrom"),
            entry("safety_event.release_id", "safety_events [*].releaseId"),
            entry("analytics_event.name", "usage_events [*].name"),
            entry("analytics_event.occurred_at", "usage_events [*].occurredAt"),
            entry("analytics_event.received_at", "usage_events [*].receivedAt"),
            entry("questionnaire_response.completed_at", "questionnaires finished[*].completedAt"),
            entry("questionnaire_response.completed_on", "questionnaires finished[*].completedOn"),
            entry("questionnaire_score.value", "questionnaires finished[*].scores[*].value"),
            entry("questionnaire_draft.started_at", "questionnaires unfinished[*].startedAt"),
            entry("questionnaire_draft.expires_at", "questionnaires unfinished[*].canBeResumedUntil"),
            entry("assessment_progress.clock_started_on", "questionnaires fourWeeksCountedFrom"),
            entry("allocation.occasion", "plan_decisions decisions[*].occasion"),
            entry("allocation.release_id", "plan_decisions decisions[*].releaseId"),
            entry("allocation.decided_at", "plan_decisions decisions[*].decidedAt"),
            entry("allocation.offer_status", "plan_decisions decisions[*].offerStatus"),
            entry("allocation.offer_reason", "plan_decisions decisions[*].offerReason"),
            entry("allocation.shown_at", "plan_decisions decisions[*].shownAt"),
            entry("allocation.closed_at", "plan_decisions decisions[*].closedAt"),
            entry("allocation_choice.made_by", "plan_decisions choices[*].madeBy"),
            entry("allocation_choice.plan", "plan_decisions choices[*].plan.plan"),
            entry("allocation_choice.pace", "plan_decisions choices[*].plan.pace"),
            entry("allocation_choice.days_per_week", "plan_decisions choices[*].daysPerWeek"),
            entry("allocation_choice.sessions_per_week", "plan_decisions choices[*].sessionsPerWeek"),
            entry("allocation_choice.minutes_per_day", "plan_decisions choices[*].minutesPerDay"),
            entry("allocation_choice.chosen_at", "plan_decisions choices[*].chosenAt"),
            entry("flexible_plan.created_at", "activities weeklyPlanSince"),
            entry("plan_week.number", "activities weeklyPlan[*].week"),
            entry("plan_week.starts_on", "activities weeklyPlan[*].weekStart"),
            entry("plan_week.ends_on", "activities weeklyPlan[*].weekEnd"),
            entry("plan_week.focus_areas", "activities weeklyPlan[*].focusAreas"),
            entry("plan_slot.position", "activities weeklyPlan[*].position"),
            entry("plan_slot.version_id", "activities weeklyPlan[*].version"),
            entry("plan_slot.pillar", "activities weeklyPlan[*].pillar"),
            entry("plan_slot.reason", "activities weeklyPlan[*].whyChosen"),
            entry("plan_slot.score", "activities weeklyPlan[*].scoreWhenChosen"),
            entry("plan_slot.release_id", "activities weeklyPlan[*].rulesVersion"),
            entry("plan_slot.status", "activities weeklyPlan[*].status"),
            entry("plan_slot.rating", "activities weeklyPlan[*].rating"),
            entry("plan_slot.created_at", "activities weeklyPlan[*].plannedAtUtc"),
            entry("activity_session.stopped_early", "activities activitiesDone[*].stoppedEarly"),
            entry("activity_session.duration_seconds", "activities activitiesDone[*].durationSeconds"),
            entry("activity_session.minutes_walked", "activities activitiesDone[*].minutesWalked"),
            entry("activity_session.done_on", "activities activitiesDone[*].date"),
            entry("activity_session.recorded_at", "activities activitiesDone[*].recordedAtUtc"),
            entry("sos_use.duration_seconds", "activities sosExercises[*].durationSeconds"),
            entry("sos_use.stress_before", "activities sosExercises[*].ratingBefore"),
            entry("sos_use.stress_after", "activities sosExercises[*].ratingAfter"),
            entry("sos_use.entry_screen", "activities sosExercises[*].openedFrom"),
            entry("sos_use.used_at", "activities sosExercises[*].usedAtUtc"),
            entry("programme_enrolment.kind", "programmes programmes[*].kind"),
            entry("programme_enrolment.programme_id", "programmes programmes[*].programme"),
            entry("programme_enrolment.status", "programmes programmes[*].status"),
            entry("programme_enrolment.left_plan", "programmes programmes[*].changedToAnotherPlan"),
            entry("programme_enrolment.pace", "programmes programmes[*].pace"),
            entry("programme_enrolment.sessions_per_week", "programmes programmes[*].sessionsPerWeek"),
            entry("programme_enrolment.started_on", "programmes programmes[*].startedOn"),
            entry("programme_enrolment.started_at", "programmes programmes[*].startedAtUtc"),
            entry("programme_enrolment.ended_at", "programmes programmes[*].endedAtUtc"),
            entry("programme_enrolment.release_id", "programmes programmes[*].rulesVersion"),
            entry("programme_completion.session_id", "programmes completedSessions[*].session"),
            entry("programme_completion.title", "programmes completedSessions[*].title"),
            entry("programme_completion.activity_id", "programmes completedSessions[*].chosenActivity"),
            entry("programme_completion.duration_seconds", "programmes completedSessions[*].durationSeconds"),
            entry("programme_completion.rating", "programmes completedSessions[*].rating"),
            entry("programme_completion.area_rating", "programmes completedSessions[*].lifeAreaRating"),
            entry("programme_completion.completed_on", "programmes completedSessions[*].completedOn"),
            entry("programme_completion.completed_at", "programmes completedSessions[*].completedAtUtc"),
            entry("add_on_decline.declined_at", "programmes declinedAddOns[*].declinedAtUtc"),
            entry("inactivity_notice.sent_at", "account_removal inactivityNoticeSentAt"));

    /** Also exported, but reworded or as JSON, so the test only looks whether something is there. */
    private static final Map<String, String> IN_OTHER_WORDS = Map.ofEntries(
            entry("safety_event.inputs", "safety_events [*].basedOn"),
            entry("analytics_event.properties", "usage_events [*].properties"),
            entry("assessment_progress.finished_occasion", "questionnaires lastFinishedSet"),
            entry("questionnaire_response.questionnaire_id", "questionnaires finished[*].questionnaire"),
            entry("questionnaire_response.occasion", "questionnaires finished[*].askedAt"),
            entry("questionnaire_response.answers", "questionnaires finished[*].answers[*].answer"),
            entry("questionnaire_score.score_key", "questionnaires finished[*].scores[*].name"),
            entry("questionnaire_draft.questionnaire_id", "questionnaires unfinished[*].questionnaire"),
            entry("questionnaire_draft.answers", "questionnaires unfinished[*].answers[*].answer"),
            entry("allocation.inputs", "plan_decisions decisions[*].inputs.scores"),
            entry("allocation.rules", "plan_decisions decisions[*].rules[*]"),
            entry("allocation.result", "plan_decisions decisions[*].result.recommended"),
            entry("allocation_choice.focus_areas", "plan_decisions choices[*].plan.focusAreas"),
            entry("plan_slot.activity_id", "activities weeklyPlan[*].activity"),
            entry("plan_slot.planned_activity_id", "activities weeklyPlan[*].firstPlanned"),
            entry("activity_session.activity_id", "activities activitiesDone[*].activity"),
            entry("sos_use.exercise_id", "activities sosExercises[*].activity"));

    private static final String LINK = "An internal ID that only links rows";
    private static final String ORDER = "Only the order of the rows";
    private static final String EDITION = "Which edition of the questionnaire or the app was used. Says nothing about the user";

    private static final Map<String, String> LEFT_OUT = Map.ofEntries(
            entry("allocation.seq", ORDER),
            entry("allocation_choice.seq", ORDER),
            entry("consent_entry.id", ORDER),
            entry("profile_change.id", ORDER),
            entry("allocation.id", LINK),
            entry("allocation_choice.allocation_id", LINK),
            entry("plan_week.id", LINK),
            entry("plan_week.allocation_id", LINK),
            entry("plan_slot.id", LINK),
            entry("plan_slot.week_id", LINK),
            entry("activity_session.id", LINK),
            entry("activity_session.slot_id", LINK),
            entry("sos_use.id", LINK),
            entry("analytics_event.id", LINK),
            entry("questionnaire_response.id", LINK),
            entry("questionnaire_score.response_id", LINK),
            entry("programme_enrolment.id", LINK),
            entry("programme_enrolment.current_user_id", LINK),
            entry("programme_completion.completion_id", LINK),
            entry("programme_completion.enrolment_id", LINK),
            entry("questionnaire_draft.version", EDITION),
            entry("questionnaire_response.version", EDITION),
            entry("questionnaire_response.release_id", EDITION),
            entry("questionnaire_score.version", EDITION),
            entry("questionnaire_score.release_id", EDITION),
            entry("questionnaire_score.completed_at", "The same as completed_at of its response"),
            entry("safety_event.source_key", "Keeps an event from being recorded twice. Repeats its time or questionnaire"),
            entry("analytics_event.reveals_health", "Describes the kind of event, not the user"),
            entry("plan_week.created_at", "The same moment as created_at of the first activities in it"),
            entry("programme_enrolment.allocated_sessions", "Repeats sessions_per_week of allocation_choice"),
            entry("account_deletion.started_at", "Only there once the account is being deleted, and then nobody can sign in"),
            entry("account_deletion.completed_at", "Only there once the account is deleted"),
            entry("one_time_code.purpose", "Always the change of address: a code to sign in is used up before an export"),
            entry("one_time_code.holder", LINK),
            entry("one_time_code.code_hash", "A secret"),
            entry("one_time_code.tries_left", "Protects the code, and is gone within a day"),
            entry("one_time_code.expires_at", "Protects the code, and is gone within a day"),
            entry("pending_signup.email", "The same as account_identity.email, and gone within a day"),
            entry("pending_signup.token_hash", "A secret"),
            entry("pending_signup.expires_at", "Protects the token, and is gone within a day"),
            entry("user_session.token_hash", "A secret"));

    @Autowired
    MockMvcTester mvc;

    @Autowired
    LocalMail mail;

    @Autowired
    ApplicationContext context;

    @Autowired
    JdbcClient service;

    @Autowired
    Retention retention;

    private Browser browser;
    private UUID user;

    @Test
    void everyColumnIsExportedOrLeftOutForAReason() {
        Set<String> accountedFor = new TreeSet<>(EXPORTED.keySet());
        accountedFor.addAll(IN_OTHER_WORDS.keySet());
        accountedFor.addAll(LEFT_OUT.keySet());
        Set<String> existing = new TreeSet<>();
        for (Schema schema : Schema.values()) {
            retention.tables(schema).stream().filter(table -> table.sensitivity() != Sensitivity.NONE)
                    .forEach(table -> columns(schema, table.name()).stream().filter(column -> !column.equals("user_id"))
                            .forEach(column -> existing.add(table.name() + "." + column)));
        }

        assertThat(existing).as("Columns with personal data, and those this test knows").isEqualTo(accountedFor);
        assertThat(accountedFor).as("Each column in one list only").hasSize(EXPORTED.size() + IN_OTHER_WORDS.size() + LEFT_OUT.size());
    }

    @Test
    void theExportHasTheValuesInTheDatabase() {
        signUpAndUseEverything();

        MvcTestResult answer = browser.get("/api/privacy/export");
        assertThat(answer).hasStatusOk();
        String export = new String(answer.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);

        EXPORTED.forEach((column, place) -> {
            List<Object> stored = stored(column);
            assertThat(stored).as("The test gives no value to " + column).isNotEmpty();
            assertThat(normal(exported(export, place))).as(column).containsAll(normal(stored));
        });
        IN_OTHER_WORDS.forEach((column, place) -> {
            assertThat(stored(column)).as("The test gives no value to " + column).isNotEmpty();
            assertThat(exported(export, place)).as(column).isNotEmpty();
        });
    }

    private void signUpAndUseEverything() {
        String address = Browser.newAddress();
        browser = new Browser(mvc, mail);
        browser.signUp(address);
        user = identity().sql("SELECT user_id FROM account_identity WHERE email = ?").param(address)
                .query((row, n) -> Uuids.read(row, "user_id")).single();
        ok(browser.put("/api/profile", "{\"sex\": \"female\", \"daysPerWeek\": 3, \"minutesPerDay\": 45}"));
        String next = Browser.read(browser.get("/api/assessments/due"), "$.next");
        while (next != null) {
            MvcTestResult questionnaire = browser.get("/api/assessments/questionnaires/" + next);
            List<String> items = Browser.read(questionnaire, "$.items[*].id");
            Map<String, Integer> answers = new HashMap<>();
            items.forEach(item -> answers.put(item, 1));
            MvcTestResult completed = browser.post("/api/assessments/questionnaires/" + next + "/complete",
                    "{\"answers\": {" + String.join(", ", items.stream().map(item -> "\"" + item + "\": 1").toList()) + "}}");
            ok(completed);
            next = Browser.read(completed, "$.next");
        }
        ok(browser.post("/api/allocation/offers/" + Browser.read(browser.get("/api/allocation"), "$.offer.id") + "/accept", "{}"));
        ok(browser.put("/api/allocation/current", "{\"focusAreas\": [\"move\"]}"));
        String slot = "/api/plan/slots/" + Browser.read(browser.get("/api/plan/week"), "$.slots[0].id");
        ok(browser.post(slot + "/complete", """
                {"completionId": "%s", "durationSeconds": 601, "minutesWalked": 11, "stoppedEarly": false}""".formatted(UUID.randomUUID())));
        ok(browser.post(slot + "/rating", "{\"rating\": 4}"));
        String today = Browser.read(browser.get("/api/me"), "$.today");
        ok(browser.put("/api/checkins/" + today, "{\"stress\": 6, \"mood\": 7, \"recordedAt\": \"%s\"}".formatted(Instant.now())));
        ok(browser.post("/api/safety/help-opened", """
                {"id": "%s", "openedAt": "%s", "screen": "/settings"}""".formatted(UUID.randomUUID(), Instant.now())));
        ok(browser.post("/api/sos/uses", """
                {"id": "%s", "exerciseId": "SOS-01", "durationSeconds": 182, "before": 9, "after": 2, "usedAt": "%s",
                 "entryScreen": "home"}""".formatted(UUID.randomUUID(), Instant.now())));
        ok(browser.post("/api/identity/email-change", "{\"newEmail\": \"%s\"}".formatted(Browser.newAddress())));

        // What needs weeks or months to happen, or isn't on offer in this release.
        insert("checkin_week", "week_start = '2025-01-06', checkins = 5, average_stress = 3.25, average_mood = 6.75");
        insert("safety_event", """
                trigger_id = 's3', source_key = 'pss10', occurred_at = '2026-01-05 09:00:00', recorded_at = '2026-01-05 09:00:01',
                release_id = 'r', shown = 'screen', inputs = '{"pss10": [30, 31]}'""");
        insert("questionnaire_draft", """
                questionnaire_id = 'fitness', version = '1', answers = '{"q1": 4}', started_at = '2026-01-05 09:00:02',
                expires_at = '2026-01-06 09:00:02'""");
        insert("programme_enrolment", """
                id = user_id, kind = 'calm', programme_id = 'calm', status = 'finished', left_plan = TRUE, pace = 'gentler',
                sessions_per_week = 3, allocated_sessions = 3, started_on = '2026-01-05', started_at = '2026-01-05 09:00:03',
                ended_at = '2026-03-02 09:00:04', release_id = 'r'""");
        insert("programme_completion", """
                completion_id = user_id, enrolment_id = user_id, session_id = 'CP-W1-S1', title = 'Finding your breath',
                activity_id = 'CAL-01', duration_seconds = 603, rating = 5, area_rating = 8, completed_on = '2026-01-05',
                completed_at = '2026-01-05 09:00:05'""");
        insert("add_on_decline", "declined_at = '2026-01-05 09:00:06'");
        insert("inactivity_notice", "sent_at = '2026-01-05 09:00:07'");
        insert("profile_change", """
                changed_at = '2026-01-05 09:00:08', sex = 'INTERSEX', days_per_week = 2, minutes_per_day = 60,
                willing_to_follow_plan = FALSE""");
        service.sql("UPDATE account SET bmi = 24.2, willing_to_follow_plan = TRUE WHERE user_id = ?")
                .param(Uuids.toBytes(user)).update();
        ok(browser.post("/api/privacy/account-deletion", "{\"confirm\": true}"));
    }

    private static void ok(MvcTestResult result) {
        assertThat(result.getResponse().getStatus()).as(result.getRequest().getRequestURI()).isLessThan(HttpStatus.MULTIPLE_CHOICES.value());
    }

    private void insert(String table, String values) {
        service.sql("INSERT INTO " + table + " SET user_id = ?, " + values.replace("= user_id", "= '0123456789abcdef'"))
                .param(Uuids.toBytes(user)).update();
    }

    private List<Object> stored(String tableAndColumn) {
        String[] name = tableAndColumn.split("\\.");
        boolean inService = columns(Schema.SERVICE, name[0]).contains(name[1]);
        boolean byHolder = name[0].equals("one_time_code");
        return (inService ? service : identity())
                .sql("SELECT %s FROM %s WHERE %s = ? AND %1$s IS NOT NULL".formatted(name[1], name[0], byHolder ? "holder" : "user_id"))
                .param(byHolder ? user.toString() : Uuids.toBytes(user)).query().singleColumn();
    }

    private static List<Object> exported(String export, String place) {
        String[] parts = place.split(" ");
        String path = "$.sections[?(@.name == '%s')].data%s%s".formatted(parts[0], parts[1].startsWith("[") ? "" : ".", parts[1]);
        return JsonPath.<List<Object>>read(export, path).stream().filter(value -> value != null).toList();
    }

    /** One spelling for values that the database and the export write differently. */
    private static Set<String> normal(List<Object> values) {
        Set<String> texts = new TreeSet<>();
        values.forEach(value -> texts.add(switch (value) {
            case LocalDateTime time -> time.toString();
            case java.sql.Timestamp time -> time.toLocalDateTime().toString();
            case java.sql.Date day -> day.toLocalDate().toString();
            case Boolean yes -> yes.toString();
            case Number number -> new BigDecimal(number.toString()).stripTrailingZeros().toPlainString();
            default -> text(value.toString());
        }));
        return texts;
    }

    private static String text(String value) {
        try {
            return LocalDateTime.parse(value.replaceFirst("(Z|\\+00:00)$", "")).toString();
        } catch (DateTimeParseException notATime) {
            return value.toLowerCase();
        }
    }

    private List<String> columns(Schema schema, String table) {
        return (schema == Schema.SERVICE ? service : identity())
                .sql("SELECT column_name FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ?")
                .param(table).query(String.class).list();
    }

    private JdbcClient identity() {
        return context.getBean("identityJdbcClient", JdbcClient.class);
    }
}
