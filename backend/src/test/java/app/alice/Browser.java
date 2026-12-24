package app.alice;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Uses the API as the web app does: it keeps cookies, copies the CSRF token, and signs in with the code from the email.
 * Each one has its own IP address, so that rate limits don't carry over between tests.
 */
public final class Browser {

    private static final String SESSION_COOKIE = "__Host-alice_session";
    private static final Pattern CODE = Pattern.compile("\\b\\d{6}\\b");

    private final MockMvcTester mvc;
    private final LocalMailConfiguration.LocalMail mail;
    private final Map<String, String> cookies = new LinkedHashMap<>();
    private final String ipAddress;

    public Browser(MockMvcTester mvc, LocalMailConfiguration.LocalMail mail) {
        this.mvc = mvc;
        this.mail = mail;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        this.ipAddress = "2001:db8:%x:%x::1".formatted(random.nextInt(0x10000), random.nextInt(0x10000));
        get("/api/auth/session");
    }

    public static String newAddress() {
        return "test-" + UUID.randomUUID() + "@example.com";
    }

    public MvcTestResult get(String path) {
        return send(HttpMethod.GET, path, null);
    }

    public MvcTestResult post(String path, String json) {
        return send(HttpMethod.POST, path, json);
    }

    public MvcTestResult put(String path, String json) {
        return send(HttpMethod.PUT, path, json);
    }

    public MvcTestResult send(HttpMethod method, String path, String json) {
        var request = mvc.method(method).uri(path).with(http -> {
            http.setRemoteAddr(ipAddress);
            return http;
        });
        cookies.forEach((name, value) -> request.cookie(new Cookie(name, value)));
        if (cookies.containsKey("XSRF-TOKEN")) {
            request.header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        MvcTestResult result = request.exchange();
        result.getResponse().getHeaders(HttpHeaders.SET_COOKIE).forEach(this::keep);
        return result;
    }

    /** Asks for a code and returns it from the email. */
    public String requestCode(String address) {
        MvcTestResult sent = post("/api/auth/code", "{\"email\": \"%s\"}".formatted(address));
        assertThat(sent).hasStatus(HttpStatus.ACCEPTED);
        return lastCode(address.strip().toLowerCase(Locale.ROOT));
    }

    public String lastCode(String address) {
        Matcher code = CODE.matcher(mail.to(address).getFirst().text());
        if (!code.find()) {
            throw new AssertionError("No code in the last email");
        }
        return code.group();
    }

    public MvcTestResult verify(String address, String code) {
        return post("/api/auth/verify", "{\"email\": \"%s\", \"code\": \"%s\"}".formatted(address, code));
    }

    /** Confirms a new address and returns the sign-up token. */
    public String confirmNewAddress(String address) {
        return read(verify(address, requestCode(address)), "$.signupToken");
    }

    /** Creates an account and is signed in afterwards. */
    public MvcTestResult signUp(String address) {
        return createAccount(confirmNewAddress(address));
    }

    public MvcTestResult createAccount(String signupToken) {
        return post("/api/account", """
                {"signupToken": "%s", "birthYear": 1990, "turned18": null, "timeZone": "Europe/London", "consents": [
                  {"type": "service", "given": true, "wordingVersion": "service-draft-1"},
                  {"type": "health_data", "given": true, "wordingVersion": "health-draft-1"},
                  {"type": "reminders", "given": false, "wordingVersion": "reminders-draft-1"}]}""".formatted(signupToken));
    }

    public String sessionToken() {
        return cookies.get(SESSION_COOKIE);
    }

    public void useSessionToken(String token) {
        cookies.put(SESSION_COOKIE, token);
    }

    public static <T> T read(MvcTestResult result, String jsonPath) {
        return JsonPath.read(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8), jsonPath);
    }

    private void keep(String setCookie) {
        String name = setCookie.substring(0, setCookie.indexOf('='));
        String value = setCookie.substring(name.length() + 1, (setCookie + ";").indexOf(';'));
        if (value.isEmpty()) {
            cookies.remove(name);
        } else {
            cookies.put(name, ResponseCookie.from(name, value).build().getValue());
        }
    }
}
