package app.alice;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import app.alice.common.Uuids;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

/** Users for tests that start after sign-in. */
public final class TestUsers {

    private TestUsers() {
    }

    /** Makes a MockMvc request as this user: {@code mvc.get().uri("/api/...").with(signedIn(userId))}. */
    public static RequestPostProcessor signedIn(UUID userId) {
        return request -> csrf().postProcessRequest(authentication(
                UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of())).postProcessRequest(request));
    }

    /** A new account row in the service database, with a random ID, so tests don't get in each other's way. */
    public static UUID create(JdbcClient service) {
        UUID userId = UUID.randomUUID();
        service.sql("INSERT INTO account (user_id, created_at) VALUES (?, ?)")
                .params(Uuids.toBytes(userId), LocalDateTime.of(2026, 1, 5, 9, 0)).update();
        return userId;
    }
}
