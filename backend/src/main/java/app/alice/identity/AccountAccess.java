package app.alice.identity;

import java.util.Optional;
import java.util.UUID;

/**
 * Says whether a signed-in user may use the app right now. Every request asks it, so that no controller has to.
 *
 * <p>The account module implements this. It is declared here because account depends on identity, not the other way.
 */
public interface AccountAccess {

    /** Empty when the account is open. With several reasons, the first in the order below. */
    Optional<Lock> lock(UUID userId);

    /** Why an account is locked. */
    enum Lock {
        /** The user asked for the account to be deleted. */
        DELETION,
        /** Consent to the service was withdrawn. */
        SERVICE,
        /** Consent to the use of health data was withdrawn. */
        HEALTH_DATA
    }
}
