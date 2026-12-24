package app.alice.identity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** What a user has agreed to. The ledger only ever grows: withdrawing adds an entry. */
public interface Consents {

    enum Type {
        SERVICE, HEALTH_DATA, REMINDERS
    }

    /** One decision, with the version of the wording the user saw. */
    record Choice(Type type, boolean given, String wordingVersion) {
    }

    /** A consent the app can't run without, that the user has withdrawn and not given again. */
    record Withdrawal(Type type, Instant at) {
    }

    boolean given(UUID userId, Type type);

    List<Choice> current(UUID userId);

    /** The withdrawals that lock the account, earliest first. */
    List<Withdrawal> withdrawals(UUID userId);

    /** Users who haven't been deleted yet and whose account was locked by a withdrawal at or before this time. */
    List<UUID> withdrawnUntil(Instant time);
}
