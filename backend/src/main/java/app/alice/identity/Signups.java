package app.alice.identity;

import java.util.List;
import java.util.UUID;

/**
 * Finishes a sign-up whose email address was already confirmed with a code.
 *
 * <p>The account and the identity are in two databases without a common transaction. So the caller first asks for the
 * reserved ID, then stores the account under it, then calls {@link #complete}. Whatever fails on the way, the same
 * request can be sent again. An account without an identity is unreachable. The next sign-up with the same address
 * within the hour picks it up, and otherwise {@link #neverFinished} finds it.
 */
public interface Signups {

    /**
     * The internal ID reserved for this sign-up. Asking again with the same token gives the same ID. Refuses consents
     * that {@link #complete} would refuse, so that nothing is stored for them.
     */
    UUID reservedUserId(String signupToken, List<Consents.Choice> consents);

    /** Stores the identity and the consents. Safe to repeat. Returns the value of the session cookie header. */
    String complete(String signupToken, List<Consents.Choice> consents);

    /** Those of these accounts that have no identity, and that no sign-up can still pick up. */
    List<UUID> neverFinished(List<UUID> userIds);
}
