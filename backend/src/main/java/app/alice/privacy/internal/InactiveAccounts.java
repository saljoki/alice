package app.alice.privacy.internal;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import app.alice.account.Accounts;
import app.alice.common.ErrorSummary;
import app.alice.common.Uuids;
import app.alice.identity.AccountAccess;
import app.alice.identity.LastUse;
import app.alice.identity.UserNotices;
import app.alice.identity.UserNotices.Notice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Tells people whose account is unused that it will be deleted, and starts the deletion once the notice is over. */
@Component
class InactiveAccounts {

    private static final Logger log = LoggerFactory.getLogger(InactiveAccounts.class);

    private final JdbcClient service;
    private final Accounts accounts;
    private final LastUse lastUse;
    private final AccountAccess access;
    private final UserNotices notices;
    private final DeletionStore deletions;
    private final Retention retention;
    private final Clock clock;

    InactiveAccounts(JdbcClient service, Accounts accounts, LastUse lastUse, AccountAccess access, UserNotices notices,
            DeletionStore deletions, Retention retention, Clock clock) {
        this.service = service;
        this.accounts = accounts;
        this.lastUse = lastUse;
        this.access = access;
        this.notices = notices;
        this.deletions = deletions;
        this.retention = retention;
        this.clock = clock;
    }

    /** Returns how many accounts failed. They are tried again next time. */
    int process() {
        Instant now = clock.instant();
        Set<UUID> inactive = new HashSet<>(lastUse.before(Retention.ago(retention.limits().inactiveAfter(), now)));
        dropNoticesOfReturned(inactive);
        List<UUID> beingDeleted = deletions.unfinished();
        int failures = 0;
        for (UUID userId : inactive) {
            if (beingDeleted.contains(userId)) {
                continue;
            }
            try {
                process(userId, now);
            } catch (RuntimeException e) {
                failures++;
                log.error("An inactive account could not be processed: {}", ErrorSummary.of(e));
            }
        }
        return failures;
    }

    private void process(UUID userId, Instant now) {
        if (access.lock(userId).isPresent()) {
            return; // already on its way to deletion, for a reason the person knows
        }
        Optional<Instant> noticeSent = noticeSent(userId);
        if (noticeSent.isEmpty()) {
            giveNotice(userId, now);
        } else if (noticeSent.get().isBefore(Retention.ago(retention.limits().inactivityNotice(), now))) {
            // Locked first, so that nobody can go on using an account that is about to disappear.
            accounts.requestDeletion(userId);
            deletions.start(userId, now);
        }
    }

    /** Sent first and recorded second: a crash in between means a second email, never a deletion without one. */
    private void giveNotice(UUID userId, Instant now) {
        notices.send(userId, Notice.INACTIVE_ACCOUNT_WILL_BE_DELETED);
        service.sql("INSERT INTO inactivity_notice (user_id, sent_at) VALUES (?, ?)")
                .params(Uuids.toBytes(userId), Timestamp.from(now)).update();
    }

    private void dropNoticesOfReturned(Set<UUID> inactive) {
        service.sql("SELECT user_id FROM inactivity_notice").query((row, number) -> Uuids.read(row, "user_id")).list()
                .stream().filter(userId -> !inactive.contains(userId)).forEach(this::dropNotice);
    }

    Optional<Instant> noticeSent(UUID userId) {
        return service.sql("SELECT sent_at FROM inactivity_notice WHERE user_id = ?").param(Uuids.toBytes(userId))
                .query(Timestamp.class).optional().map(Timestamp::toInstant);
    }

    void dropNotice(UUID userId) {
        service.sql("DELETE FROM inactivity_notice WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
    }
}
