package app.alice.privacy.internal;

import java.time.LocalDate;
import java.util.UUID;

import app.alice.account.Accounts;
import app.alice.common.ErrorSummary;
import app.alice.identity.AccountAccess;
import app.alice.identity.AccountAccess.Lock;
import app.alice.identity.UserNotices;
import app.alice.identity.UserNotices.Notice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class DeletionService {

    private static final Logger log = LoggerFactory.getLogger(DeletionService.class);

    private final Accounts accounts;
    private final AccountAccess access;
    private final UserNotices notices;

    DeletionService(Accounts accounts, AccountAccess access, UserNotices notices) {
        this.accounts = accounts;
        this.access = access;
        this.notices = notices;
    }

    /** Locks the account from now on and confirms it by email. Asking again changes nothing. */
    LocalDate request(UUID userId) {
        boolean repeated = access.lock(userId).filter(lock -> lock == Lock.DELETION).isPresent();
        LocalDate deletionOn = accounts.requestDeletion(userId);
        if (!repeated) {
            sendReceipt(userId);
        }
        return deletionOn;
    }

    /** The request counts even when the mail provider is down. */
    private void sendReceipt(UUID userId) {
        try {
            notices.send(userId, Notice.ACCOUNT_DELETION_REQUESTED);
        } catch (RuntimeException e) {
            log.error("A deletion receipt could not be sent: {}", ErrorSummary.of(e));
        }
    }
}
