package app.alice;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import app.alice.common.SignedIn;
import app.alice.common.Uuids;
import jakarta.servlet.http.Cookie;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

/** Users for tests that start after sign-in. */
public final class TestUsers {

    private TestUsers() {
    }

    /** Makes a MockMvc request as this user: {@code mvc.get().uri("/api/...").with(signedIn(userId))}. */
    public static RequestPostProcessor signedIn(UUID userId) {
        return as(userId, null);
    }

    /** As {@link #signedIn}, for endpoints that need a recent sign-in ({@link SignedIn#requireFresh}). */
    public static RequestPostProcessor signedInAt(UUID userId, Instant time) {
        return as(userId, new SignedIn(time.plus(Duration.ofMinutes(10))));
    }

    private static RequestPostProcessor as(UUID userId, @Nullable SignedIn details) {
        var user = UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of());
        user.setDetails(details);
        return request -> withCsrfToken(authentication(user).postProcessRequest(request));
    }

    /**
     * Sends the CSRF token as the web app does. Don't use Spring's {@code csrf()}: it swaps the token repository of the
     * application that all tests share, and from then on real CSRF cookies are refused.
     */
    private static MockHttpServletRequest withCsrfToken(MockHttpServletRequest request) {
        Cookie[] cookies = Objects.requireNonNullElse(request.getCookies(), new Cookie[0]);
        Cookie[] withToken = Arrays.copyOf(cookies, cookies.length + 1);
        withToken[cookies.length] = new Cookie("XSRF-TOKEN", "test");
        request.setCookies(withToken);
        request.addHeader("X-XSRF-TOKEN", "test");
        return request;
    }

    /** A new account row in the service database, with a random ID, so tests don't get in each other's way. */
    public static UUID create(JdbcClient service) {
        UUID userId = UUID.randomUUID();
        service.sql("INSERT INTO account (user_id, created_at, birth_year, time_zone) VALUES (?, ?, ?, ?)")
                .params(Uuids.toBytes(userId), LocalDateTime.of(2026, 1, 5, 9, 0), 1990, "Europe/London").update();
        return userId;
    }
}
