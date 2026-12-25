package app.alice.identity.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import app.alice.BackendTest;
import app.alice.Browser;
import app.alice.LocalMailConfiguration.LocalMail;
import app.alice.account.Accounts;
import app.alice.common.ApiException;
import app.alice.common.Uuids;
import app.alice.identity.AccountAccess;
import app.alice.identity.Consents.Type;
import app.alice.identity.UserNotices;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;

/** Goes through every endpoint there is, so a new controller is covered without a new test. */
@BackendTest
class LockedAccountTest {

    private static final Set<String> PUBLIC = Set.of("GET /api/auth/session", "POST /api/auth/code",
            "POST /api/auth/verify", "POST /api/auth/abandon-signup", "POST /api/auth/sign-out", "POST /api/account",
            "GET /api/safety/resources");
    private static final Set<String> OPEN_WHEN_LOCKED = Set.of("GET /api/me", "GET /api/consents", "POST /api/consents",
            "GET /api/privacy/export", "POST /api/privacy/account-deletion", "POST /api/auth/sign-out-everywhere");

    @Autowired
    MockMvcTester mvc;

    @Autowired
    LocalMail mail;

    @Autowired
    Accounts accounts;

    @Autowired
    AccountAccess access;

    @Autowired
    @IdentityDb
    JdbcClient identity;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mappings;

    @Autowired
    ConsentLedger ledger;

    @Autowired
    RateLimits rateLimits;

    @Autowired
    IdentityValues values;

    private String address;
    private Browser browser;
    private UUID userId;

    @BeforeEach
    void signUp() {
        address = Browser.newAddress();
        browser = new Browser(mvc, mail);
        browser.signUp(address);
        userId = identity.sql("SELECT user_id FROM account_identity WHERE email = ?").param(address)
                .query((row, n) -> Uuids.read(row, "user_id")).single();
    }

    @Test
    void withoutASignInOnlyPublicEndpointsAnswer() {
        Browser stranger = new Browser(mvc, mail);

        assertThat(endpoints()).isNotEmpty().allSatisfy(endpoint -> {
            boolean refused = endpoint.callWith(stranger).getResponse().getStatus() == HttpStatus.UNAUTHORIZED.value();
            assertThat(refused).isEqualTo(!PUBLIC.contains(endpoint.toString()));
        });
    }

    @Test
    void withdrawingConsentLocksEverythingElse() {
        for (String consent : List.of("service:service-draft-1", "health_data:health-draft-1")) {
            String[] parts = consent.split(":");
            decide(parts[0], false, parts[1]);
            assertLockedWith("consent_required");
            decide(parts[0], true, parts[1]);
            assertThat(browser.get("/api/identity")).hasStatusOk();
        }
    }

    @Test
    void withdrawingRemindersLocksNothing() {
        decide("reminders", true, "reminders-draft-1");
        decide("reminders", false, "reminders-draft-1");

        assertThat(browser.get("/api/identity")).hasStatusOk();
    }

    /** An open browser is enough to withdraw, and 30 days later everything is gone. */
    @Test
    void theOwnerHearsOnceAboutAWithdrawalThatLocksTheAccount() {
        decide("reminders", true, "reminders-draft-1");
        decide("reminders", false, "reminders-draft-1");
        int before = mail.to(address).size();

        decide("health_data", false, "health-draft-1");
        decide("health_data", false, "health-draft-1");
        decide("service", false, "service-draft-1");

        assertThat(mail.to(address)).hasSize(before + 1).first()
                .satisfies(message -> assertThat(message.subject()).isEqualTo("You withdrew your consent"));
    }

    @Test
    void withdrawingAgainAndAgainDoesNotFillTheMailbox() {
        int before = mail.to(address).size();

        for (int i = 0; i < 5; i++) {
            decide("service", true, "service-draft-1");
            decide("service", false, "service-draft-1");
        }

        assertThat(mail.to(address)).hasSize(before + 3);
        assertLockedWith("consent_required");
    }

    @Test
    void aWithdrawalCountsWhenTheEmailFails() {
        UserNotices noMail = (user, notice) -> {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "email_not_sent", "The email could not be sent");
        };

        new ConsentController(ledger, access, noMail, rateLimits, values).decide(userId, new ConsentController.Decision(Type.SERVICE, false, ""));

        assertLockedWith("consent_required");
    }

    @Test
    void askingForDeletionLocksEverythingElseForGood() {
        accounts.requestDeletion(userId);
        assertLockedWith("account_locked");

        decide("service", false, "service-draft-1");
        assertLockedWith("account_locked");
        decide("service", true, "service-draft-1");
        assertLockedWith("account_locked");
    }

    private void assertLockedWith(String code) {
        assertThat(endpoints()).allSatisfy(endpoint -> {
            if (PUBLIC.contains(endpoint.toString()) || OPEN_WHEN_LOCKED.contains(endpoint.toString())) {
                return;
            }
            assertThat(endpoint.callWith(browser)).hasStatus(HttpStatus.FORBIDDEN).bodyJson()
                    .extractingPath("$.code").isEqualTo(code);
        });
        assertThat(browser.get("/api/me")).hasStatusOk();
        assertThat(browser.get("/api/consents")).hasStatusOk();
        assertThat(browser.get("/api/auth/session")).hasStatusOk();
    }

    private void decide(String type, boolean given, String version) {
        assertThat(browser.post("/api/consents", "{\"type\": \"%s\", \"given\": %s, \"wordingVersion\": \"%s\"}"
                .formatted(type, given, version))).hasStatusOk();
    }

    private List<Endpoint> endpoints() {
        List<Endpoint> endpoints = new ArrayList<>();
        mappings.getHandlerMethods().keySet().forEach(mapping -> mapping.getPatternValues().stream()
                .filter(pattern -> pattern.startsWith("/api/"))
                .forEach(pattern -> mapping.getMethodsCondition().getMethods()
                        .forEach(method -> endpoints.add(new Endpoint(method.asHttpMethod(), pattern)))));
        return endpoints;
    }

    private record Endpoint(HttpMethod method, String pattern) {

        MvcTestResult callWith(Browser browser) {
            return browser.send(method, pattern.replaceAll("\\{[^}]+}", "1"), method == HttpMethod.GET ? null : "{}");
        }

        @Override
        public String toString() {
            return method + " " + pattern;
        }
    }
}
