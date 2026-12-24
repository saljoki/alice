package app.alice.common;

import java.time.Clock;
import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Whether the user proved only just now, with a code, who they are. Carried as the details of the current
 * {@link Authentication}.
 */
public record SignedIn(Instant freshUntil) {

    /**
     * For actions that a session left open on a shared computer must not allow. Refuses with
     * {@code fresh_sign_in_required} when the last sign-in is too long ago ({@code session.freshMinutes}).
     */
    public static void requireFresh(Clock clock) {
        Authentication user = SecurityContextHolder.getContext().getAuthentication();
        if (user == null || !(user.getDetails() instanceof SignedIn signedIn) || clock.instant().isAfter(signedIn.freshUntil)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "fresh_sign_in_required", "Sign in again to do this");
        }
    }
}
