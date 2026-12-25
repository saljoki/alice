package app.alice.identity.internal;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.stream.IntStream;

import app.alice.BackendTest;
import app.alice.Browser;
import app.alice.LocalMailConfiguration.LocalMail;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

@BackendTest
@ExtendWith(OutputCaptureExtension.class)
class SignInTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    LocalMail mail;

    @Autowired
    @IdentityDb
    JdbcClient identity;

    @Test
    void aNewAddressGetsASignUpTokenAndAKnownOneASession() {
        String address = Browser.newAddress();
        Browser first = new Browser(mvc, mail);
        assertThat(first.get("/api/auth/session")).hasStatusOk().bodyJson().isStrictlyEqualTo("{\"signedIn\": false}");

        assertThat(first.signUp(address)).hasStatus(HttpStatus.CREATED);
        assertThat(first.get("/api/auth/session")).bodyJson().isStrictlyEqualTo("{\"signedIn\": true}");

        Browser second = new Browser(mvc, mail);
        assertThat(second.verify(address.toUpperCase(), second.requestCode("  " + address.toUpperCase())))
                .hasStatusOk().bodyJson().isStrictlyEqualTo("{\"status\": \"signed_in\"}");
        assertThat(second.get("/api/identity")).hasStatusOk().bodyJson()
                .isStrictlyEqualTo("{\"email\": \"%s\"}".formatted(address));
    }

    @Test
    void theCookieCanNotBeReadByScriptsOrSentByOtherSites() {
        MvcTestResult signedUp = new Browser(mvc, mail).signUp(Browser.newAddress());

        assertThat(signedUp.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .startsWith("__Host-alice_session=")
                .contains("Path=/;", "Max-Age=7776000", "Secure", "HttpOnly", "SameSite=Strict")
                .doesNotContain("Domain");
    }

    @Test
    void askingForACodeGivesTheSameAnswerForKnownAndUnknownAddresses() {
        String known = Browser.newAddress();
        new Browser(mvc, mail).signUp(known);
        String unknown = Browser.newAddress();
        Browser browser = new Browser(mvc, mail);

        for (String address : List.of(known, unknown)) {
            assertThat(browser.post("/api/auth/code", "{\"email\": \"%s\"}".formatted(address)))
                    .hasStatus(HttpStatus.ACCEPTED).body().isEmpty();
        }
        assertThat(mail.to(known).getFirst().text().replaceAll("\\d{6}", ""))
                .isEqualTo(mail.to(unknown).getFirst().text().replaceAll("\\d{6}", ""));
    }

    @Test
    void aCodeWorksOnceAndOnlyForItsAddress() {
        String address = Browser.newAddress();
        String other = Browser.newAddress();
        Browser browser = new Browser(mvc, mail);
        String code = browser.requestCode(address);
        browser.requestCode(other);

        assertInvalidCode(browser.verify(other, code.equals(browser.lastCode(other)) ? "x" : code));
        assertThat(browser.verify(address, code.substring(0, 3) + " " + code.substring(3))).hasStatusOk();
        assertInvalidCode(browser.verify(address, code));
        assertInvalidCode(browser.verify(Browser.newAddress(), code));
    }

    @Test
    void aNewCodeReplacesTheFormerOne() {
        String address = Browser.newAddress();
        Browser browser = new Browser(mvc, mail);
        String former = browser.requestCode(address);
        String latest = browser.requestCode(address);

        if (!former.equals(latest)) {
            assertInvalidCode(browser.verify(address, former));
        }
        assertThat(browser.verify(address, latest)).hasStatusOk();
    }

    @Test
    void theFifthTryStillWorksAndTheSixthDoesNot() {
        Browser browser = new Browser(mvc, mail);
        String patient = Browser.newAddress();
        String patientCode = browser.requestCode(patient);
        IntStream.range(0, 4).forEach(i -> assertInvalidCode(browser.verify(patient, wrong(patientCode))));
        assertThat(browser.verify(patient, patientCode)).hasStatusOk();

        String unlucky = Browser.newAddress();
        String unluckyCode = browser.requestCode(unlucky);
        IntStream.range(0, 5).forEach(i -> assertInvalidCode(browser.verify(unlucky, wrong(unluckyCode))));
        assertInvalidCode(browser.verify(unlucky, unluckyCode));
    }

    @Test
    void requestsAtTheSameMomentCanNotUseACodeTwice() {
        String address = Browser.newAddress();
        Browser browser = new Browser(mvc, mail);
        String code = browser.requestCode(address);

        long successes = IntStream.range(0, 4).parallel()
                .filter(i -> new Browser(mvc, mail).verify(address, code).getResponse().getStatus() == 200).count();

        assertThat(successes).isEqualTo(1);
    }

    @Test
    void onlyThreeCodesPerQuarterOfAnHourGoToOneAddress() {
        String address = Browser.newAddress();
        IntStream.range(0, 3).forEach(i -> new Browser(mvc, mail).requestCode(address));

        assertThat(new Browser(mvc, mail).post("/api/auth/code", "{\"email\": \"%s\"}".formatted(address)))
                .hasStatus(HttpStatus.TOO_MANY_REQUESTS).bodyJson().extractingPath("$.code").isEqualTo("too_many_requests");
        assertThat(mail.to(address)).hasSize(3);
        // Most providers put this into the same mailbox.
        assertThat(new Browser(mvc, mail).post("/api/auth/code", "{\"email\": \"%s\"}".formatted(address.replace("@", "+more@"))))
                .hasStatus(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void oneClientCanNotTryManyCodes() {
        Browser browser = new Browser(mvc, mail);
        IntStream.range(0, 30).forEach(i -> assertInvalidCode(browser.verify(Browser.newAddress(), "123456")));

        assertThat(browser.verify(Browser.newAddress(), "123456")).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"email\": \"not an address\"}", "{\"email\": null}", "{}", "nonsense"})
    void refusesARequestWithoutAnAddress(String body) {
        assertThat(new Browser(mvc, mail).post("/api/auth/code", body)).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void refusesARequestWithoutTheCsrfToken() {
        assertThat(mvc.post().uri("/api/auth/code").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\"}".formatted(Browser.newAddress())))
                .hasStatus(HttpStatus.FORBIDDEN).bodyJson().extractingPath("$.code").isEqualTo("invalid_csrf_token");
    }

    /** A form on a neighbouring subdomain could plant the cookie and send the same value along, but never a header. */
    @Test
    void aTokenInAFormFieldDoesNotCount() {
        String planted = "planted";
        String masked = Base64.getUrlEncoder()
                .encodeToString(("\0".repeat(planted.length()) + planted).getBytes(StandardCharsets.UTF_8));

        assertThat(mvc.post().uri("/api/auth/sign-out").cookie(new Cookie("XSRF-TOKEN", planted)).param("_csrf", masked))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.post().uri("/api/auth/sign-out").cookie(new Cookie("XSRF-TOKEN", planted)).header("X-XSRF-TOKEN", planted))
                .hasStatus(HttpStatus.NO_CONTENT);
    }

    /** The web app sends several requests at once. With a new token in every answer, some of them would be refused. */
    @Test
    void theCsrfTokenStaysTheSameWhileSignedIn() {
        Browser browser = new Browser(mvc, mail);
        browser.signUp(Browser.newAddress());

        assertThat(browser.get("/api/me")).hasStatusOk().headers().doesNotContainHeader(HttpHeaders.SET_COOKIE);
        assertThat(browser.post("/api/auth/code", "{\"email\": \"%s\"}".formatted(Browser.newAddress()))).hasStatus(HttpStatus.ACCEPTED)
                .headers().doesNotContainHeader(HttpHeaders.SET_COOKIE);
    }

    @Test
    void signingOutEndsTheSessionAndCanBeRepeated() {
        Browser browser = new Browser(mvc, mail);
        browser.signUp(Browser.newAddress());
        String token = browser.sessionToken();

        assertThat(browser.post("/api/auth/sign-out", null)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(browser.post("/api/auth/sign-out", null)).hasStatus(HttpStatus.NO_CONTENT);
        browser.useSessionToken(token);

        assertThat(browser.get("/api/me")).hasStatus(HttpStatus.UNAUTHORIZED).body().isEmpty();
    }

    @Test
    void signingOutEverywhereEndsEverySessionOfThisUserOnly() {
        String address = Browser.newAddress();
        Browser phone = new Browser(mvc, mail);
        String signupToken = phone.confirmNewAddress(address);
        phone.createAccount(signupToken);
        Browser laptop = new Browser(mvc, mail);
        laptop.verify(address, laptop.requestCode(address));
        Browser someoneElse = new Browser(mvc, mail);
        someoneElse.signUp(Browser.newAddress());

        assertThat(laptop.post("/api/auth/sign-out-everywhere", null)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(phone.get("/api/me")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(laptop.get("/api/me")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(phone.createAccount(signupToken)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(someoneElse.get("/api/me")).hasStatusOk();
    }

    /** Otherwise someone who lost a phone would believe that it is signed out. */
    @Test
    void signingOutEverywhereWithoutASessionSaysThatNothingHappened() {
        String address = Browser.newAddress();
        Browser phone = new Browser(mvc, mail);
        phone.signUp(address);
        Browser laptop = new Browser(mvc, mail);
        laptop.verify(address, laptop.requestCode(address));
        laptop.post("/api/auth/sign-out", null);

        assertThat(laptop.post("/api/auth/sign-out-everywhere", null)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(phone.get("/api/me")).hasStatusOk();
    }

    @Test
    void theSignUpTokenDoesNotSignInAnyoneAfterSigningOut() {
        Browser browser = new Browser(mvc, mail);
        String signupToken = browser.confirmNewAddress(Browser.newAddress());
        assertThat(browser.createAccount(signupToken)).hasStatus(HttpStatus.CREATED);
        assertThat(browser.post("/api/auth/sign-out", null)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(browser.createAccount(signupToken)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT).bodyJson()
                .extractingPath("$.code").isEqualTo("invalid_signup_token");
        assertThat(browser.get("/api/auth/session")).bodyJson().isStrictlyEqualTo("{\"signedIn\": false}");
    }

    @Test
    void someoneTooYoungLeavesNoAddressBehindAndTheLimitsStillCount() {
        String address = Browser.newAddress();
        Browser browser = new Browser(mvc, mail);
        String signupToken = browser.confirmNewAddress(address);
        browser.requestCode(address);
        assertThat(rowsWith(address)).isEqualTo(2);

        assertThat(abandon(browser, signupToken)).hasStatus(HttpStatus.NO_CONTENT)
                .headers().doesNotContainHeader(HttpHeaders.SET_COOKIE);
        assertThat(abandon(browser, signupToken)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(rowsWith(address)).isZero();
        assertThat(browser.createAccount(signupToken)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT).bodyJson()
                .extractingPath("$.code").isEqualTo("invalid_signup_token");
        browser.requestCode(address);
        assertThat(browser.post("/api/auth/code", "{\"email\": \"%s\"}".formatted(address)))
                .hasStatus(HttpStatus.TOO_MANY_REQUESTS);
    }

    /** The sign-up token works for an hour, also once there is an account. The answer to creating it can get lost. */
    @Test
    void givingUpASignUpNeverTouchesAnAccountButSaysThatThereIsOne() {
        String address = Browser.newAddress();
        Browser browser = new Browser(mvc, mail);
        String signupToken = browser.confirmNewAddress(address);
        browser.createAccount(signupToken);

        for (int i = 0; i < 2; i++) {
            assertThat(abandon(browser, signupToken)).hasStatus(HttpStatus.CONFLICT).bodyJson()
                    .extractingPath("$.code").isEqualTo("account_exists");
        }

        assertStillThere(browser, address);
    }

    @Test
    void givingUpASignUpLeavesSomeoneElseAloneWhoHasTakenTheAddressSince() {
        String address = Browser.newAddress();
        String signupToken = new Browser(mvc, mail).confirmNewAddress(address);
        Browser owner = new Browser(mvc, mail);
        owner.signUp(Browser.newAddress());
        assertThat(owner.post("/api/identity/email-change", "{\"newEmail\": \"%s\"}".formatted(address)))
                .hasStatus2xxSuccessful();
        assertThat(owner.post("/api/identity/email-change/confirm", "{\"code\": \"%s\"}".formatted(owner.lastCode(address))))
                .hasStatusOk();

        assertThat(abandon(new Browser(mvc, mail), signupToken)).hasStatus(HttpStatus.CONFLICT);

        assertStillThere(owner, address);
    }

    /** Whoever doesn't hold the token of a sign-up learns nothing. */
    @Test
    void anUnknownTokenGetsTheSameAnswerAsOneThatWorked() {
        assertThat(abandon(new Browser(mvc, mail), Tokens.create())).hasStatus(HttpStatus.NO_CONTENT).body().isEmpty();
    }

    @RepeatedTest(5)
    void givingUpAndJoiningAtTheSameMomentLeavesAWholeAccountOrNone() {
        String address = Browser.newAddress();
        String signupToken = new Browser(mvc, mail).confirmNewAddress(address);
        List<Browser> browsers = List.of(new Browser(mvc, mail), new Browser(mvc, mail));

        List<Integer> answers = IntStream.range(0, 2).parallel().mapToObj(i -> i == 0
                ? abandon(browsers.get(i), signupToken) : browsers.get(i).createAccount(signupToken))
                .map(result -> result.getResponse().getStatus()).toList();

        // Whoever gave up hears which of the two it was.
        assertThat(answers).isIn(List.of(204, 422), List.of(409, 201));
        boolean joined = answers.getLast() == 201;
        assertThat(browsers.getLast().get("/api/me")).hasStatus(joined ? HttpStatus.OK : HttpStatus.UNAUTHORIZED);
        assertThat(identity.sql("SELECT COUNT(*) FROM account_identity WHERE email = ?").param(address)
                .query(Integer.class).single()).isEqualTo(joined ? 1 : 0);
        assertThat(rowsWith(address)).isEqualTo(joined ? 2 : 0);
    }

    @Test
    void signingInAgainReplacesTheSessionOfThisBrowser() {
        String address = Browser.newAddress();
        Browser browser = new Browser(mvc, mail);
        browser.signUp(address);
        String former = browser.sessionToken();

        browser.verify(address, browser.requestCode(address));
        assertThat(browser.sessionToken()).isNotEqualTo(former);
        assertThat(browser.get("/api/me")).hasStatusOk();
        browser.useSessionToken(former);
        assertThat(browser.get("/api/me")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void nothingThatSignsSomeoneInIsStoredOrLoggedInTheClear(CapturedOutput output) {
        String address = Browser.newAddress();
        Browser browser = new Browser(mvc, mail);
        String code = browser.requestCode(address);
        browser.verify("Not An Address " + address, code);
        byte[] stored = identity.sql("SELECT code_hash FROM one_time_code WHERE holder = ?").param(address)
                .query(byte[].class).single();
        assertThat(stored).hasSize(32).isNotEqualTo(Tokens.hash(code));

        browser.signUp(address);
        assertThat(identity.sql("SELECT COUNT(*) FROM user_session WHERE token_hash = ?")
                .param(Tokens.hash(browser.sessionToken())).query(Integer.class).single()).isEqualTo(1);
        assertThat(output).doesNotContain(address).doesNotContain(browser.sessionToken());
    }

    private static MvcTestResult abandon(Browser browser, String signupToken) {
        return browser.post("/api/auth/abandon-signup", "{\"signupToken\": \"%s\"}".formatted(signupToken));
    }

    /** The session goes on, and a code sent to the address opens the same account. */
    private void assertStillThere(Browser signedIn, String address) {
        MvcTestResult me = signedIn.get("/api/me");
        assertThat(me).hasStatusOk();
        Browser phone = new Browser(mvc, mail);
        phone.verify(address, phone.requestCode(address));
        assertThat(phone.get("/api/me")).hasStatusOk().bodyJson()
                .hasPathSatisfying("$.accountId", id -> assertThat(id).isEqualTo(Browser.<String>read(me, "$.accountId")))
                .hasPathSatisfying("$.access", access -> assertThat(access).isEqualTo("active"));
    }

    /** In every table of this database that can hold an address. */
    private int rowsWith(String address) {
        return identity.sql("""
                        SELECT (SELECT COUNT(*) FROM pending_signup WHERE email = :address)
                            + (SELECT COUNT(*) FROM one_time_code WHERE email = :address)
                            + (SELECT COUNT(*) FROM account_identity WHERE email = :address)""")
                .param("address", address).query(Integer.class).single();
    }

    private static String wrong(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    private static void assertInvalidCode(MvcTestResult result) {
        assertThat(result).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT).bodyJson()
                .extractingPath("$.code").isEqualTo("invalid_code");
    }
}
