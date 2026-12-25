package app.alice.privacy.internal;

import java.time.Clock;
import java.util.UUID;

import app.alice.account.Accounts;
import app.alice.common.Job;
import org.springframework.stereotype.Component;

/** Every night: deletes the accounts whose day has come, after a request or a withdrawn consent (D-33, D-63). */
@Component
class DeleteAccountsJob implements Job {

    private final Accounts accounts;
    private final DeletionStore deletions;
    private final AccountEraser eraser;
    private final Clock clock;

    DeleteAccountsJob(Accounts accounts, DeletionStore deletions, AccountEraser eraser, Clock clock) {
        this.accounts = accounts;
        this.deletions = deletions;
        this.eraser = eraser;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "delete-accounts";
    }

    @Override
    public int run() {
        for (UUID userId : accounts.dueForDeletion()) {
            deletions.start(userId, clock.instant());
        }
        return eraser.eraseAll(deletions.unfinished());
    }
}
