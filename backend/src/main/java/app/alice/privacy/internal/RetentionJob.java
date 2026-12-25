package app.alice.privacy.internal;

import java.time.Clock;
import java.time.Instant;
import java.time.Period;
import java.util.List;
import java.util.UUID;

import app.alice.common.ErrorSummary;
import app.alice.common.Job;
import app.alice.common.Purge;
import app.alice.identity.ConsentProof;
import app.alice.privacy.internal.Retention.Table;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Every night, before {@code delete-accounts}: ends whatever has reached its limit in {@code retention.yaml} (M4-1). */
@Component
class RetentionJob implements Job {

    private static final Logger log = LoggerFactory.getLogger(RetentionJob.class);

    private final Retention retention;
    private final List<Purge> purges;
    private final InactiveAccounts inactiveAccounts;
    private final DeletionStore deletions;
    private final ConsentProof consentProof;
    private final Clock clock;

    RetentionJob(Retention retention, List<Purge> purges, InactiveAccounts inactiveAccounts, DeletionStore deletions,
            ConsentProof consentProof, Clock clock) {
        this.retention = retention;
        this.purges = purges;
        this.inactiveAccounts = inactiveAccounts;
        this.deletions = deletions;
        this.consentProof = consentProof;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "retention";
    }

    @Override
    public int run() {
        Instant now = clock.instant();
        int failures = 0;
        for (Table table : retention.tables()) {
            if (table.period().isPresent()) {
                failures += purge(table, table.period().get(), now) ? 0 : 1;
            }
        }
        failures += inactiveAccounts.process();
        forgetOldDeletions(now);
        return failures;
    }

    private boolean purge(Table table, Period period, Instant now) {
        List<Purge> matching = purges.stream().filter(purge -> purge.table().equals(table.name())).toList();
        if (matching.size() != 1) {
            log.error("{} has a limit in retention.yaml, but {} Purge components instead of one", table.name(), matching.size());
            return false;
        }
        try {
            matching.getFirst().purgeBefore(Retention.ago(period, now));
            return true;
        } catch (RuntimeException e) {
            log.error("Old rows of {} could not be removed: {}", table.name(), ErrorSummary.of(e));
            return false;
        }
    }

    /** The marker goes last: it is what says that the consent records may go. */
    private void forgetOldDeletions(Instant now) {
        for (UUID userId : deletions.completedBefore(Retention.ago(retention.limits().proofKeptAfterDeletion(), now))) {
            consentProof.delete(userId);
            deletions.forget(userId);
        }
    }
}
