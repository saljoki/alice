package app.alice.identity;

import java.util.UUID;

/** Emails a user known only by internal ID. */
public interface UserNotices {

    enum Notice {
        INACTIVE_ACCOUNT_WILL_BE_DELETED, ACCOUNT_DELETION_REQUESTED, CONSENT_WITHDRAWN
    }

    void send(UUID userId, Notice notice);
}
