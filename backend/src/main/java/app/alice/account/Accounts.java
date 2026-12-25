package app.alice.account;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

public interface Accounts {

    /** Fails with {@code not_found} if there is no such account. */
    Account get(UUID userId);

    /** Today in the user's own time zone. */
    LocalDate today(UUID userId);

    /**
     * Locks the account at once and starts the wait before deletion (D-63). Returns the day it will be deleted. Asking
     * again changes nothing.
     */
    LocalDate requestDeletion(UUID userId);

    /**
     * Accounts to delete now, because the wait is over after a deletion request or a withdrawn consent (D-33), or because
     * their sign-up was never finished. From then on the deletion can't be stopped. An account stays on this list until
     * the account module's own data is deleted, so delete that last: then a deletion that failed halfway is picked up
     * again.
     */
    List<UUID> dueForDeletion();

    /** Published inside the transaction in which the user changes their days per week or minutes per day. */
    record TimeCommitmentChanged(UUID userId) {
    }

    record Account(UUID userId, Instant createdAt, ZoneId timeZone, Profile profile) {
    }
}
