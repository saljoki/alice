package app.alice.account;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

public interface Accounts {

    /** Fails with {@code not_found} if there is no such account. */
    Account get(UUID userId);

    /** Today in the user's own time zone. */
    LocalDate today(UUID userId);

    record Account(UUID userId, Instant createdAt, ZoneId timeZone, Profile profile) {
    }
}
