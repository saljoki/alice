package app.alice.identity.internal;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;

/**
 * The cookie that holds the session token. Browsers only accept the {@code __Host-} prefix for a cookie that is
 * secure and belongs to exactly this host.
 */
final class SessionCookie {

    static final String NAME = "__Host-alice_session";

    private SessionCookie() {
    }

    static Optional<String> read(HttpServletRequest request) {
        return Optional.ofNullable(request.getCookies()).stream().flatMap(Arrays::stream)
                .filter(cookie -> NAME.equals(cookie.getName())).map(Cookie::getValue).findFirst();
    }

    /** Header value that sets the cookie. The server decides when a session ends, the cookie just lasts as long. */
    static String set(String token, Duration lifetime) {
        return build(token, lifetime);
    }

    static String clear() {
        return build("", Duration.ZERO);
    }

    private static String build(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value).httpOnly(true).secure(true).sameSite("Strict").path("/").maxAge(maxAge)
                .build().toString();
    }
}
