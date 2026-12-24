package app.alice.privacy.internal;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import app.alice.common.Job;
import org.springframework.stereotype.Component;

/** After a restore, before users are let in: deletes again every account that was deleted since the backup (M4-3). */
@Component
class ReplayDeletionsJob implements Job {

    private final DeletionStore deletions;
    private final DeletionLog deletionLog;
    private final AccountEraser eraser;
    private final Clock clock;

    ReplayDeletionsJob(DeletionStore deletions, DeletionLog deletionLog, AccountEraser eraser, Clock clock) {
        this.deletions = deletions;
        this.deletionLog = deletionLog;
        this.eraser = eraser;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "replay-deletions";
    }

    /** Repeats every remembered deletion, also those the backup already contains: harmless, and simpler to trust. */
    @Override
    public int run() {
        List<UUID> deleted = deletionLog.remembered();
        deleted.forEach(userId -> deletions.start(userId, clock.instant()));
        return eraser.eraseAll(deleted);
    }
}
