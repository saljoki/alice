package app.alice;

import static app.alice.TestUsers.signedIn;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sends recognisable values to every endpoint there is and looks for them in the log (M0-10). New endpoints are
 * included by themselves. When you add a request field, add it to {@link #values}.
 */
@BackendTest
class LogPrivacyTest {

    private static final String TEXT = "canary-7f3a";
    private static final String MAIL = "canary-7f3a@example.com";
    private static final String CODE = "739164";
    private static final int NUMBER = 73916482;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcClient service;

    @Autowired
    JsonMapper json;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping endpoints;

    private final Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
    private final ListAppender<ILoggingEvent> lines = new ListAppender<>();

    @BeforeEach
    void capture() {
        lines.start();
        root.addAppender(lines);
    }

    @AfterEach
    void release() {
        root.detachAppender(lines);
    }

    @Test
    void nothingAUserSendsReachesTheLog() {
        UUID user = TestUsers.create(service);
        List<String> bodies = new ArrayList<>(List.of(
                json.writeValueAsString(values(NUMBER)),            // right shapes, numbers out of range
                json.writeValueAsString(values(TEXT)),              // text where numbers belong
                "{\"email\": \"" + MAIL + "\", \"code\": " + CODE)); // broken JSON
        int requests = 0;
        for (RequestMappingInfo endpoint : endpoints.getHandlerMethods().keySet()) {
            for (String pattern : endpoint.getPatternValues()) {
                for (HttpMethod method : endpoint.getMethodsCondition().getMethods().stream()
                        .map(httpMethod -> HttpMethod.valueOf(httpMethod.name())).toList()) {
                    for (String body : bodies) {
                        String path = pattern.replaceAll("\\{[^}]+}", method == HttpMethod.GET ? UUID.randomUUID().toString() : TEXT);
                        mvc.method(method).uri(path + "?note=" + TEXT + "&days=" + TEXT).with(signedIn(user))
                                .cookie(new Cookie("session", TEXT)).header("Authorization", "Bearer " + TEXT)
                                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
                        requests++;
                    }
                }
            }
        }

        assertThat(requests).isPositive();
        assertThat(lines.list.stream().filter(line -> line.getLoggerName().endsWith(".RequestLog"))).hasSizeGreaterThanOrEqualTo(requests);
        assertThat(lines.list).as("Requests refused before they reached their endpoint prove nothing. If they lack a CSRF "
                + "token, another test used Spring's csrf(), which breaks the application they share. Use TestUsers instead")
                .noneSatisfy(line -> assertThat(line.getFormattedMessage()).contains("(no route)"));
        assertThat(lines.list.stream().map(LogPrivacyTest::everythingIn))
                .allSatisfy(line -> assertThat(line).doesNotContain(TEXT, CODE, String.valueOf(NUMBER), user.toString()));
    }

    /** Every request field in the API contract. */
    private static Map<String, Object> values(Object number) {
        Map<String, Object> values = new TreeMap<>();
        for (String name : List.of("signupToken", "wordingVersion", "timeZone", "type", "sex", "date", "recordedAt", "id",
                "screen", "openedAt", "exerciseId", "usedAt", "entryScreen", "activityId", "completionId", "plan", "status",
                "note", "text")) {
            values.put(name, TEXT);
        }
        for (String name : List.of("stress", "mood", "before", "after", "rating", "birthYear", "daysPerWeek", "minutesPerDay",
                "heightCm", "weightKg", "durationSeconds", "minutesWalked", "pace", "sessionsPerWeek")) {
            values.put(name, number);
        }
        values.put("email", MAIL);
        values.put("newEmail", MAIL);
        values.put("code", CODE);
        values.put("answers", Map.of(TEXT, number));
        values.put("consents", List.of(Map.of("type", "service", "given", true, "wordingVersion", TEXT)));
        values.put("events", List.of(Map.of("id", TEXT, "name", TEXT, "occurredAt", TEXT, "properties", Map.of(TEXT, TEXT))));
        values.put("focusAreas", List.of(TEXT));
        values.put("confirm", true);
        values.put("given", true);
        values.put("turned18", true);
        values.put("stoppedEarly", false);
        return values;
    }

    private static String everythingIn(ILoggingEvent line) {
        return line.getFormattedMessage() + line.getMDCPropertyMap() + line.getKeyValuePairs()
                + (line.getThrowableProxy() == null ? "" : ThrowableProxyUtil.asString(line.getThrowableProxy()));
    }
}
