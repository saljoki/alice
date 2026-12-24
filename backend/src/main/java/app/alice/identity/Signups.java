package app.alice.identity;

import java.util.List;
import java.util.UUID;

/** Finishes a sign-up whose email address was already confirmed with a code. */
public interface Signups {

    /** The internal ID reserved for this sign-up. Asking again with the same token gives the same ID. */
    UUID reservedUserId(String signupToken);

    /** Stores the identity and the consents. Safe to repeat. Returns the value of the session cookie header. */
    String complete(String signupToken, List<Consents.Choice> consents);
}
