package app.alice.account.internal;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

import app.alice.BackendTest;
import app.alice.Browser;
import app.alice.LocalMailConfiguration.LocalMail;
import app.alice.TestUsers;
import app.alice.account.Accounts;
import app.alice.account.Profile;
import app.alice.account.internal.AccountRepository.ReplacedAnswers;
import app.alice.analytics.Analytics;
import app.alice.common.ApiException;
import app.alice.common.Uuids;
import app.alice.config.Release;
import app.alice.identity.Consents;
import app.alice.identity.Signups;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static app.alice.TestUsers.signedIn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@BackendTest
class AccountTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    LocalMail mail;

    @Autowired
    JdbcClient db;

    @Autowired
    AccountService accounts;

    @Autowired
    AccountRepository repository;

    @Autowired
    AccountValues values;

    @Autowired
    Release release;

    @Autowired
    Consents consents;

    @Autowired
    Signups signups;

    @Autowired
    ApplicationContext context;

    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);

    private final Analytics analytics = mock(Analytics.class);

    @Test
    void signingUpCreatesAnOpenAccount() {
        Browser browser = new Browser(mvc, mail);

        MvcTestResult created = browser.signUp(Browser.newAddress());

        assertThat(created).hasStatus(HttpStatus.CREATED).bodyJson().isStrictlyEqualTo("""
                {"accountId": "%s", "access": "active", "lockedBecause": null, "deletionOn": null,
                 "profile": {"sex": null, "daysPerWeek": null, "minutesPerDay": null, "willingToFollowPlan": null, "hasBmi": false},
                 "asks": {"willingToFollowPlan": false, "bodyMeasurements": false},
                 "timeZone": "Europe/London", "today": "%s"}""".formatted(Browser.read(created, "$.accountId"), LocalDate.now(ZoneId.of("Europe/London"))));
        assertThat(browser.get("/api/me")).hasStatusOk();
        assertThat(browser.get("/api/consents")).hasStatusOk().bodyJson()
                .extractingPath("$.consents[*].type").asArray().containsExactly("service", "health_data", "reminders");
    }

    @Test
    void sendingTheSignUpAgainGivesTheSameAccount() {
        Browser browser = new Browser(mvc, mail);
        String token = browser.confirmNewAddress(Browser.newAddress());

        browser.createAccount(token);
        String email = Browser.read(browser.get("/api/identity"), "$.email");
        assertThat(browser.createAccount(token)).hasStatus(HttpStatus.CREATED);

        assertThat(browser.get("/api/identity")).bodyJson().extractingPath("$.email").isEqualTo(email);
        assertThat(browser.get("/api/consents")).bodyJson().extractingPath("$.consents").asArray().hasSize(3);
    }

    @Test
    void signUpsAtTheSameMomentGiveOneAccount() {
        String token = new Browser(mvc, mail).confirmNewAddress(Browser.newAddress());

        long created = IntStream.range(0, 4).parallel()
                .filter(i -> new Browser(mvc, mail).createAccount(token).getResponse().getStatus() == 201).count();

        assertThat(created).isEqualTo(4);
        Browser browser = new Browser(mvc, mail);
        browser.createAccount(token);
        assertThat(browser.get("/api/consents")).bodyJson().extractingPath("$.consents").asArray().hasSize(3);
    }

    @Test
    void aSignUpThatFailedBetweenTheTwoDatabasesCarriesOnWithTheSameId() {
        String address = Browser.newAddress();
        Browser browser = new Browser(mvc, mail);
        UUID userId = signups.reservedUserId(browser.confirmNewAddress(address), List.of(
                new Consents.Choice(Consents.Type.SERVICE, true, "service-draft-1"),
                new Consents.Choice(Consents.Type.HEALTH_DATA, true, "health-draft-1")));
        accounts.create(userId, 1990, ZoneId.of("Europe/London"));
        int before = countAccounts();

        // The user comes back, confirms the address again and gets another token.
        assertThat(browser.signUp(address)).hasStatus(HttpStatus.CREATED);

        assertThat(countAccounts()).isEqualTo(before);
        assertThat(newestAccount()).isEqualTo(userId);
        assertThat(browser.get("/api/consents")).bodyJson().extractingPath("$.consents[?(@.type == 'health_data')].given")
                .asArray().containsExactly(true);
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            invalid_signup_token    | "signupToken": "unknown"
            under_18                | "birthYear": 2015
            invalid_birth_year      | "birthYear": 1850
            invalid_birth_year      | "birthYear": 2300
            invalid_time_zone       | "timeZone": "Mars/Olympus"
            invalid_time_zone       | "timeZone": "+01:00"
            consent_required        | "consents": []
            consent_required        | "consents": [{"type": "service", "given": true, "wordingVersion": "service-draft-1"}]
            invalid_wording_version | "consents": [{"type": "service", "given": true, "wordingVersion": "old"}, {"type": "health_data", "given": true, "wordingVersion": "health-draft-1"}]
            """, delimiter = '|', quoteCharacter = '`')
    void aRefusedSignUpStoresNothing(String code, String change) {
        Browser browser = new Browser(mvc, mail);
        String token = browser.confirmNewAddress(Browser.newAddress());
        int before = countAccounts();

        // JSON takes the last value of a field that is there twice.
        assertThat(browser.post("/api/account", """
                {"signupToken": "%s", "birthYear": 1990, "timeZone": "Europe/London", "consents": [
                  {"type": "service", "given": true, "wordingVersion": "service-draft-1"},
                  {"type": "health_data", "given": true, "wordingVersion": "health-draft-1"}], %s}""".formatted(token, change)))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT).bodyJson().extractingPath("$.code").isEqualTo(code);

        assertThat(countAccounts()).isEqualTo(before);
        assertThat(browser.get("/api/me")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(browser.createAccount(token)).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void theProfileCanBeChangedInParts() {
        UUID userId = TestUsers.create(db);

        assertThat(put(userId, "/api/profile", "{\"sex\": \"prefer_not_to_say\", \"daysPerWeek\": 3, \"minutesPerDay\": 45}"))
                .hasStatusOk().bodyJson().extractingPath("$.profile").asMap()
                .containsEntry("sex", "prefer_not_to_say").containsEntry("daysPerWeek", 3).containsEntry("minutesPerDay", 45);
        assertThat(put(userId, "/api/profile", "{\"daysPerWeek\": 7, \"minutesPerDay\": 120}"))
                .hasStatusOk().bodyJson().extractingPath("$.profile").asMap()
                .containsEntry("sex", "prefer_not_to_say").containsEntry("daysPerWeek", 7);
    }

    @ParameterizedTest
    @CsvSource({"0, 30", "8, 30", "3, 0", "3, 20", "3, 135"})
    void daysAndMinutesMustBeOnOffer(int days, int minutes) {
        assertThat(put(TestUsers.create(db), "/api/profile",
                "{\"daysPerWeek\": %d, \"minutesPerDay\": %d}".formatted(days, minutes)))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT).bodyJson()
                .extractingPath("$.code").isEqualTo("invalid_time_commitment");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"daysPerWeek\": 3}", "{\"minutesPerDay\": 30}",
            "{\"sex\": \"other\", \"daysPerWeek\": 3, \"minutesPerDay\": 30}"})
    void anIncompleteOrUnknownProfileIsRefused(String body) {
        assertThat(put(TestUsers.create(db), "/api/profile", body)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void bodyMeasurementsAreNotKeptWhileNothingNeedsThem() {
        UUID userId = TestUsers.create(db);

        assertThat(put(userId, "/api/profile", """
                {"daysPerWeek": 3, "minutesPerDay": 30, "willingToFollowPlan": true, "heightCm": 175, "weightKg": 70}"""))
                .hasStatusOk();

        assertThat(accounts.get(userId).profile().bmi()).isNull();
        assertThat(accounts.get(userId).profile().willingToFollowPlan()).isNull();
    }

    @Test
    void withTheCalmProgrammeHeightAndWeightBecomeABmi() {
        UUID userId = TestUsers.create(db);
        Release withCalm = mock(Release.class);
        when(withCalm.offered()).thenReturn(new Release.Offered(true, false, false));
        AccountService calm = new AccountService(repository, consents, signups, values, withCalm, analytics, events,
                Clock.systemUTC());

        calm.changeProfile(userId, null, 3, 30, true, new BigDecimal("175"), new BigDecimal("70"));
        calm.changeProfile(userId, null, 4, 30, null, null, null);

        assertThat(calm.get(userId).profile()).isEqualTo(new Profile(1990, null, 4, 30, true, new BigDecimal("22.9")));
        assertThat(mvc.get().uri("/api/me").with(signedIn(userId))).bodyJson()
                .hasPathSatisfying("$.profile.hasBmi", hasBmi -> assertThat(hasBmi).isEqualTo(true))
                .doesNotHavePath("$.profile.bmi");
        for (String[] wrong : new String[][] {{"99", "70"}, {"251", "70"}, {"175", "24.9"}, {"175", "400.1"}, {"175", null}}) {
            assertThatThrownBy(() -> calm.changeProfile(userId, null, 3, 30, true, new BigDecimal(wrong[0]),
                    wrong[1] == null ? null : new BigDecimal(wrong[1])))
                    .isInstanceOfSatisfying(ApiException.class,
                            e -> assertThat(e.code()).isEqualTo("invalid_body_measurements"));
        }
    }

    @Test
    void whatAnAnswerReplacedStaysKnownWithTheTimeOfTheChange() {
        UUID userId = TestUsers.create(db);
        Release withCalm = mock(Release.class);
        when(withCalm.offered()).thenReturn(new Release.Offered(true, false, false));
        IntFunction<AccountService> onDay = day -> new AccountService(repository, consents, signups, values, withCalm,
                analytics, events, Clock.fixed(Instant.parse("2026-03-01T10:00:00Z").plus(Duration.ofDays(day)), ZoneOffset.UTC));

        onDay.apply(0).changeProfile(userId, null, 3, 30, true, new BigDecimal("175"), new BigDecimal("70"));
        onDay.apply(1).changeProfile(userId, Profile.Sex.FEMALE, 3, 30, true, new BigDecimal("175"), new BigDecimal("75"));
        assertThat(repository.replacedAnswers(userId)).as("Neither a first answer nor another weight").isEmpty();

        onDay.apply(2).changeProfile(userId, Profile.Sex.FEMALE, 5, 30, true, null, null);
        onDay.apply(3).changeProfile(userId, Profile.Sex.FEMALE, 5, 30, true, null, null);
        onDay.apply(4).changeProfile(userId, null, 5, 30, null, null, null);
        onDay.apply(5).changeProfile(userId, Profile.Sex.PREFER_NOT_TO_SAY, 3, 45, false, null, null);

        assertThat(repository.replacedAnswers(userId)).containsExactly(
                new ReplacedAnswers(Instant.parse("2026-03-03T10:00:00Z"), null, 3, null, null),
                new ReplacedAnswers(Instant.parse("2026-03-06T10:00:00Z"), Profile.Sex.FEMALE, 5, 30, true));
    }

    @Test
    void theSameChangeSentSeveralTimesAtOnceIsNotedOnce() {
        UUID userId = TestUsers.create(db);
        put(userId, "/api/profile", "{\"daysPerWeek\": 3, \"minutesPerDay\": 30}");

        long saved = IntStream.range(0, 4).parallel()
                .filter(i -> put(userId, "/api/profile", "{\"daysPerWeek\": 5, \"minutesPerDay\": 30}")
                        .getResponse().getStatus() == 200).count();

        assertThat(saved).isEqualTo(4);
        assertThat(repository.replacedAnswers(userId)).extracting(ReplacedAnswers::daysPerWeek).containsExactly(3);
    }

    @Test
    void replacedAnswersAreForgottenAtTheirLimitAndWithTheAccount() {
        UUID userId = TestUsers.create(db);
        at(Instant.parse("2026-03-01T10:00:00Z")).changeProfile(userId, null, 1, 30, null, null, null);
        at(Instant.parse("2026-03-02T10:00:00Z")).changeProfile(userId, null, 2, 30, null, null, null);
        at(Instant.parse("2026-03-03T10:00:00Z")).changeProfile(userId, null, 3, 30, null, null, null);

        new ProfileChangePurge(repository).purgeBefore(Instant.parse("2026-03-03T00:00:00Z"));
        assertThat(repository.replacedAnswers(userId)).extracting(ReplacedAnswers::daysPerWeek).containsExactly(2);
        assertThat(accounts.get(userId).profile().daysPerWeek()).isEqualTo(3);

        new AccountPersonalData(repository).delete(userId);
        assertThat(repository.replacedAnswers(userId)).isEmpty();
    }

    @Test
    void usageEventsAreRecordedOnceForTheStartAndForEveryChangeOfTime() {
        UUID userId = UUID.randomUUID();
        AccountService service = at(Instant.parse("2026-06-30T12:00:00Z"));

        service.create(userId, 1990, ZoneId.of("Europe/London"));
        service.create(userId, 1990, ZoneId.of("Europe/London"));
        verify(analytics).track(userId, "onboarding_started", Map.of());

        service.changeProfile(userId, null, 3, 30, null, null, null);
        service.changeProfile(userId, null, 3, 30, null, null, null);
        verifyNoMoreInteractions(analytics, events);

        service.changeProfile(userId, null, 3, 45, null, null, null);
        service.changeProfile(userId, null, 3, 45, null, null, null);
        verify(analytics).track(userId, "time_commitment_changed", Map.of("days_per_week", 3, "minutes_per_day", 45));
        service.changeProfile(userId, null, 4, 45, null, null, null);
        verify(analytics).track(userId, "time_commitment_changed", Map.of("days_per_week", 4, "minutes_per_day", 45));
        verify(events, times(2)).publishEvent(new Accounts.TimeCommitmentChanged(userId));
        verifyNoMoreInteractions(analytics, events);
    }

    @Test
    void todayFollowsTheTimeZoneOfTheUser() {
        UUID userId = TestUsers.create(db);
        AccountService lateEvening = at(Instant.parse("2026-06-30T23:30:00Z"));

        assertThat(lateEvening.today(userId)).isEqualTo("2026-07-01");
        assertThat(put(userId, "/api/account/time-zone", "{\"timeZone\": \"America/New_York\"}"))
                .hasStatusOk().bodyJson().extractingPath("$.timeZone").isEqualTo("America/New_York");
        assertThat(lateEvening.today(userId)).isEqualTo("2026-06-30");
        assertThat(put(userId, "/api/account/time-zone", "{\"timeZone\": \"London\"}"))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void aRequestedDeletionIsDueAfterTheWaitAndKeepsItsFirstDate() {
        UUID userId = TestUsers.create(db);
        Instant request = Instant.parse("2027-01-10T12:00:00Z");
        Instant due = request.plus(Duration.ofDays(28));

        assertThat(at(request).requestDeletion(userId)).isEqualTo("2027-02-07");
        assertThat(at(request.plus(Duration.ofDays(3))).requestDeletion(userId)).isEqualTo("2027-02-07");

        assertThat(at(due.minusSeconds(1)).dueForDeletion()).doesNotContain(userId);
        assertThat(at(due).dueForDeletion()).contains(userId);
        new AccountPersonalData(repository).delete(userId);
        assertThat(at(due).dueForDeletion()).doesNotContain(userId);
    }

    @Test
    void aWithdrawnConsentLeadsToDeletionThatCanBeStoppedUntilItIsDue() {
        Browser browser = new Browser(mvc, mail);
        browser.signUp(Browser.newAddress());
        UUID userId = newestAccount();
        assertThat(browser.post("/api/consents", """
                {"type": "health_data", "given": false, "wordingVersion": "health-draft-1"}""")).hasStatusOk();
        LocalDate deletionOn = LocalDate.now(ZoneId.of("Europe/London")).plusDays(30);

        assertThat(browser.get("/api/me")).hasStatusOk().bodyJson()
                .hasPathSatisfying("$.access", access -> assertThat(access).isEqualTo("locked"))
                .hasPathSatisfying("$.lockedBecause", reason -> assertThat(reason).isEqualTo("health_data"))
                .hasPathSatisfying("$.deletionOn", date -> assertThat(date).isEqualTo(deletionOn.toString()));
        assertThat(at(Instant.now().plus(Duration.ofDays(29))).dueForDeletion()).doesNotContain(userId);

        String consent = """
                {"type": "health_data", "given": %s, "wordingVersion": "health-draft-1"}""";
        browser.post("/api/consents", consent.formatted(true));
        assertThat(browser.get("/api/me")).bodyJson().extractingPath("$.access").isEqualTo("active");
        assertThat(at(Instant.now().plus(Duration.ofDays(31))).dueForDeletion()).doesNotContain(userId);

        browser.post("/api/consents", consent.formatted(false));
        assertThat(at(Instant.now().plus(Duration.ofDays(31))).dueForDeletion()).contains(userId);
        browser.post("/api/consents", consent.formatted(true));
        assertThat(browser.get("/api/me")).bodyJson().extractingPath("$.lockedBecause").isEqualTo("deletion");
    }

    @Test
    void askingForDeletionAfterWithdrawingConsentNeverMovesTheDayBack() {
        Browser browser = new Browser(mvc, mail);
        browser.signUp(Browser.newAddress());
        UUID userId = newestAccount();
        browser.post("/api/consents", """
                {"type": "service", "given": false, "wordingVersion": "service-draft-1"}""");
        Instant withdrawn = Instant.now();
        String promised = Browser.read(browser.get("/api/me"), "$.deletionOn");

        LocalDate deletionOn = at(withdrawn.plus(Duration.ofDays(10))).requestDeletion(userId);

        assertThat(deletionOn).isEqualTo(promised);
        assertThat(browser.get("/api/me")).bodyJson().extractingPath("$.deletionOn").isEqualTo(promised);
        assertThat(at(withdrawn.plus(Duration.ofDays(29))).dueForDeletion()).doesNotContain(userId);
        assertThat(at(withdrawn.plus(Duration.ofDays(30))).dueForDeletion()).contains(userId);
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "[null]", "[{\"given\": true, \"wordingVersion\": \"service-draft-1\"}]",
            "[{\"type\": \"service\", \"wordingVersion\": \"service-draft-1\"}]", "[{\"type\": \"service\", \"given\": true}]"})
    void aConsentWithAPartMissingIsRefused(String consents) {
        assertThat(new Browser(mvc, mail).post("/api/account", """
                {"signupToken": "unknown", "birthYear": 1990, "timeZone": "Europe/London", "consents": %s}""".formatted(consents)))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aSignUpThatBrokeOffLeavesNoAccountBehind() {
        String abandonedToken = new Browser(mvc, mail).confirmNewAddress(Browser.newAddress());
        UUID abandoned = signups.reservedUserId(abandonedToken, List.of(
                new Consents.Choice(Consents.Type.SERVICE, true, "service-draft-1"),
                new Consents.Choice(Consents.Type.HEALTH_DATA, true, "health-draft-1")));
        accounts.create(abandoned, 1990, ZoneId.of("Europe/London"));
        new Browser(mvc, mail).signUp(Browser.newAddress());
        UUID finished = newestAccount();
        UUID used = TestUsers.create(db);
        put(used, "/api/profile", "{\"daysPerWeek\": 2, \"minutesPerDay\": 30}");

        // While the sign-up token works, the user can still carry on.
        assertThat(at(Instant.now().plus(Duration.ofDays(2))).dueForDeletion()).doesNotContain(abandoned);

        context.getBean("identityJdbcClient", JdbcClient.class).sql("UPDATE pending_signup SET expires_at = ? WHERE user_id = ?")
                .params(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1), Uuids.toBytes(abandoned)).update();
        assertThat(at(Instant.now().plus(Duration.ofHours(23))).dueForDeletion()).doesNotContain(abandoned);
        assertThat(at(Instant.now().plus(Duration.ofHours(25))).dueForDeletion())
                .contains(abandoned).doesNotContain(finished, used);
    }

    @Test
    void theExportHasEverythingTheUserGaveUs() {
        UUID userId = TestUsers.create(db);
        AccountService changedOn = at(Instant.parse("2026-02-01T10:00:00Z"));
        changedOn.changeProfile(userId, Profile.Sex.FEMALE, 4, 30, null, null, null);
        changedOn.changeProfile(userId, null, 2, 30, null, null, null);

        assertThat(new AccountPersonalData(repository).export(userId)).hasToString(
                "Export[createdAt=2026-01-05T09:00:00Z, timeZone=Europe/London, birthYear=1990, sex=FEMALE, daysPerWeek=2, "
                        + "minutesPerDay=30, willingToFollowPlan=null, bodyMassIndex=null, deletionRequestedAt=null, "
                        + "replacedAnswers=[ReplacedAnswers[replacedAt=2026-02-01T10:00:00Z, sex=null, daysPerWeek=4, "
                        + "minutesPerDay=null, willingToFollowPlan=null]]]");
    }

    private MvcTestResult put(UUID userId, String path, String json) {
        return mvc.put().uri(path).with(signedIn(userId)).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    private AccountService at(Instant time) {
        return new AccountService(repository, consents, signups, values, release, analytics, events,
                Clock.fixed(time, ZoneOffset.UTC));
    }

    private int countAccounts() {
        return db.sql("SELECT COUNT(*) FROM account").query(Integer.class).single();
    }

    private UUID newestAccount() {
        return db.sql("SELECT user_id FROM account ORDER BY created_at DESC LIMIT 1")
                .query((row, n) -> Uuids.read(row, "user_id")).single();
    }
}
