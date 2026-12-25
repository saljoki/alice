package app.alice.account.internal;

import java.time.Instant;

import app.alice.common.Purge;
import org.springframework.stereotype.Component;

/** Forgets what someone had answered in "About you" long before they changed it. */
@Component
class ProfileChangePurge implements Purge {

    private final AccountRepository accounts;

    ProfileChangePurge(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public String table() {
        return "profile_change";
    }

    @Override
    public void purgeBefore(Instant limit) {
        accounts.forgetReplacedAnswers(limit);
    }
}
