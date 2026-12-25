package app.alice.identity.internal;

import app.alice.BackendTest;
import app.alice.Browser;
import app.alice.LocalMailConfiguration.LocalMail;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

@BackendTest
class EmailChangeTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    LocalMail mail;

    @Autowired
    @IdentityDb
    JdbcClient identity;

    @Test
    void theNewAddressHasToBeConfirmedAndOtherSessionsEnd() {
        String former = Browser.newAddress();
        String latest = Browser.newAddress();
        Browser browser = new Browser(mvc, mail);
        browser.signUp(former);
        Browser otherDevice = new Browser(mvc, mail);
        otherDevice.verify(former, otherDevice.requestCode(former));

        requestChange(browser, latest);
        assertThat(browser.get("/api/identity")).bodyJson().extractingPath("$.email").isEqualTo(former);
        assertThat(confirm(browser, browser.lastCode(latest))).hasStatusOk().bodyJson()
                .extractingPath("$.email").isEqualTo(latest);

        assertThat(browser.get("/api/identity")).hasStatusOk().bodyJson().extractingPath("$.email").isEqualTo(latest);
        assertThat(otherDevice.get("/api/me")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mail.to(former).getFirst().subject()).contains("has changed");
        assertThat(mail.to(former).getFirst().text()).doesNotContain(latest);
    }

    @Test
    void anOpenSessionAloneIsNotEnough() {
        String address = Browser.newAddress();
        Browser browser = new Browser(mvc, mail);
        browser.signUp(address);

        signedInLonger(address, 9);
        requestChange(browser, Browser.newAddress());
        signedInLonger(address, 2);
        for (MvcTestResult refused : new MvcTestResult[] {
                browser.post("/api/identity/email-change", "{\"newEmail\": \"%s\"}".formatted(Browser.newAddress())),
                browser.get("/api/privacy/export")}) {
            assertThat(refused).hasStatus(HttpStatus.FORBIDDEN).bodyJson().extractingPath("$.code")
                    .isEqualTo("fresh_sign_in_required");
        }
    }

    /** Moves the last sign-in further into the past. */
    private void signedInLonger(String address, int minutes) {
        identity.sql("""
                        UPDATE user_session JOIN account_identity USING (user_id)
                        SET authenticated_at = authenticated_at - INTERVAL ? MINUTE WHERE email = ?""")
                .params(minutes, address).update();
    }

    @Test
    void theFormerAddressCanStartAnAccountOfItsOwn() {
        String former = Browser.newAddress();
        Browser mover = new Browser(mvc, mail);
        String moversToken = mover.confirmNewAddress(former);
        mover.createAccount(moversToken);
        String latest = Browser.newAddress();
        requestChange(mover, latest);
        confirm(mover, mover.lastCode(latest));

        Browser newcomer = new Browser(mvc, mail);
        assertThat(newcomer.signUp(former)).hasStatus(HttpStatus.CREATED);

        assertThat(newcomer.get("/api/identity")).bodyJson().extractingPath("$.email").isEqualTo(former);
        assertThat(mover.get("/api/identity")).bodyJson().extractingPath("$.email").isEqualTo(latest);
        assertThat(mover.createAccount(moversToken)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void anAddressWithAnAccountIsOnlyRevealedToWhoeverReadsItsEmail() {
        String taken = Browser.newAddress();
        new Browser(mvc, mail).signUp(taken);
        String own = Browser.newAddress();
        Browser browser = new Browser(mvc, mail);
        browser.signUp(own);

        requestChange(browser, taken);
        assertThat(confirm(browser, browser.lastCode(taken))).hasStatus(HttpStatus.CONFLICT).bodyJson()
                .extractingPath("$.code").isEqualTo("email_in_use");

        assertThat(browser.get("/api/identity")).bodyJson().extractingPath("$.email").isEqualTo(own);
    }

    @Test
    void aSignInCodeCanNotConfirmAChange() {
        String latest = Browser.newAddress();
        Browser browser = new Browser(mvc, mail);
        browser.signUp(Browser.newAddress());
        requestChange(browser, latest);
        String changeCode = browser.lastCode(latest);
        String signInCode = browser.requestCode(latest);

        if (!signInCode.equals(changeCode)) {
            assertThat(confirm(browser, signInCode)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        }
        assertThat(confirm(browser, changeCode)).hasStatusOk();
    }

    private static void requestChange(Browser browser, String address) {
        assertThat(browser.post("/api/identity/email-change", "{\"newEmail\": \"%s\"}".formatted(address)))
                .hasStatus(HttpStatus.ACCEPTED);
    }

    private static MvcTestResult confirm(Browser browser, String code) {
        return browser.post("/api/identity/email-change/confirm", "{\"code\": \"%s\"}".formatted(code));
    }
}
