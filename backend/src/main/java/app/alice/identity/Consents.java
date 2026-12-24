package app.alice.identity;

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

    boolean given(UUID userId, Type type);

    List<Choice> current(UUID userId);
}
