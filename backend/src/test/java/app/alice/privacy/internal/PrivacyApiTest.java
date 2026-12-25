package app.alice.privacy.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

import java.time.Duration;
import java.time.Instant;
import java.time.Period;
import java.util.List;
import java.util.UUID;

import app.alice.BackendTest;
import app.alice.TestUsers;
import app.alice.account.Accounts;
import app.alice.common.SignedIn;
import app.alice.identity.AccountAccess;
import app.alice.privacy.internal.Retention.Basis;
import app.alice.privacy.internal.Retention.Schema;
import app.alice.privacy.internal.Retention.Sensitivity;
import app.alice.privacy.internal.Retention.Table;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@BackendTest
class PrivacyApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcClient service;

    @Autowired
    Accounts accounts;

    @Autowired
    AccountAccess access;

    private UUID user;

    @BeforeEach
    void createUser() {
        user = TestUsers.create(service);
    }

    @Test
    void exportIsADownloadWithEverySectionExplained() {
        MvcTestResult export = mvc.get().uri("/api/privacy/export").with(signedIn(60)).exchange();

        assertThat(export).hasStatusOk().hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
        assertThat(export.getResponse().getHeader("Content-Disposition"))
                .matches("attachment; filename=\"alice-data-\\d{4}-\\d\\d-\\d\\d\\.json\"");
        assertThat(export.getResponse().getHeader("Cache-Control")).contains("no-store");
        assertThat(export).bodyJson().extractingPath("$.sections[?(@.name == 'account_removal')].about[0].keptFor")
                .asArray().containsExactly("As long as you have an account, and 6 years after");
    }

    @ParameterizedTest
    @CsvSource({"account_life, As long as you have an account", "P1D, 1 day", "P90D, 90 days", "P12M, 12 months", "P2Y, 24 months"})
    void theExportSaysInPlainWordsHowLongDataIsKept(String keep, String expected) {
        Table table = new Table("checkin", Schema.SERVICE, "Check-ins", Sensitivity.PERSONAL, Basis.CONTRACT, keep, "Deleted", null);

        assertThat(DataExport.keptFor(table, Period.ofYears(6))).isEqualTo(expected);
    }

    @Test
    void aRequestedDeletionCanBeRepeatedAndTheDataStillExported() {
        assertThat(requestDeletion("{\"confirm\": true}", 60)).hasStatusOk();
        MvcTestResult again = requestDeletion("{\"confirm\": true}", 60);

        assertThat(again).hasStatusOk().bodyJson().extractingPath("$.deletionOn")
                .isEqualTo(accounts.requestDeletion(user).toString());
        assertThat(mvc.get().uri("/api/privacy/export").with(signedIn(60))).hasStatusOk();
    }

    @Test
    void bothNeedASignInInTheLastTenMinutes() {
        assertThat(mvc.get().uri("/api/privacy/export").with(signedIn(590))).hasStatusOk();

        for (MvcTestResult answer : new MvcTestResult[] {
                mvc.get().uri("/api/privacy/export").with(signedIn(610)).exchange(),
                mvc.get().uri("/api/privacy/export").with(TestUsers.signedIn(user)).exchange(),
                requestDeletion("{\"confirm\": true}", 610)}) {
            assertThat(answer).hasStatus(HttpStatus.FORBIDDEN).bodyJson().extractingPath("$.code").isEqualTo("fresh_sign_in_required");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"confirm\": false}", "{}", "", "[]"})
    void nothingIsDeletedWithoutConfirmation(String body) {
        assertThat(requestDeletion(body, 60)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(access.lock(user)).isEmpty();
    }

    @Test
    void strangersGetNothing() {
        assertThat(mvc.get().uri("/api/privacy/export")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MvcTestResult requestDeletion(String body, int signedInSecondsAgo) {
        return mvc.post().uri("/api/privacy/account-deletion").with(signedIn(signedInSecondsAgo))
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private RequestPostProcessor signedIn(int secondsAgo) {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(user, null, List.of());
        authentication.setDetails(new SignedIn(Instant.now().minusSeconds(secondsAgo).plus(Duration.ofMinutes(10))));
        // TestUsers takes care of the CSRF token. Spring's csrf() would break it for every other test.
        return request -> authentication(authentication).postProcessRequest(TestUsers.signedIn(user).postProcessRequest(request));
    }
}
