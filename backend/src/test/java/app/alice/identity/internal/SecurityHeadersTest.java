package app.alice.identity.internal;

import app.alice.BackendTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

@BackendTest
class SecurityHeadersTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    ApplicationContext context;

    @Test
    void answersCarryTheHeadersForASinglePageApp() {
        assertThat(mvc.get().uri("/api/auth/session").secure(true)).headers()
                .hasHeaderSatisfying("Content-Security-Policy", policy -> assertThat(policy.getFirst())
                        .contains("default-src 'self'", "frame-ancestors 'none'").doesNotContain("unsafe"))
                .hasValue("Referrer-Policy", "no-referrer")
                .hasValue("X-Content-Type-Options", "nosniff")
                .hasValue("X-Frame-Options", "DENY")
                .containsHeaders("Permissions-Policy", "Strict-Transport-Security")
                .hasHeaderSatisfying("Cache-Control", cache -> assertThat(cache.getFirst()).contains("no-store"));
    }

    @Test
    void readingTheSessionSetsACsrfCookieThatScriptsCanRead() {
        assertThat(mvc.get().uri("/api/auth/session").secure(true)).cookies()
                .hasCookieSatisfying("XSRF-TOKEN", cookie -> {
                    assertThat(cookie.isHttpOnly()).isFalse();
                    assertThat(cookie.getSecure()).isTrue();
                });
    }

    @Test
    void thereIsNoDefaultUser() {
        assertThat(context.getBeansOfType(UserDetailsService.class)).isEmpty();
    }
}
