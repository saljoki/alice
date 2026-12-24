package app.alice.privacy.internal;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import app.alice.common.ErrorSummary;
import app.alice.common.PersonalData;
import app.alice.common.Uuids;
import app.alice.privacy.internal.Retention.Schema;
import app.alice.privacy.internal.Retention.Table;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Deletes everything about a user. No transaction covers both databases, so it works in steps that can all be
 * repeated: the deletion is unfinished until the very last one, and the next run starts it again from the beginning.
 */
@Component
class AccountEraser {

    private static final Logger log = LoggerFactory.getLogger(AccountEraser.class);

    /** The account row keeps the account locked while the rest is deleted. Who the user is goes after everything else. */
    private static final List<String> LAST = List.of("account", "identity");

    private final List<PersonalData> modules;
    private final DeletionStore deletions;
    private final DeletionLog deletionLog;
    private final Retention retention;
    private final JdbcClient service;
    private final Clock clock;

    AccountEraser(List<PersonalData> modules, DeletionStore deletions, DeletionLog deletionLog, Retention retention,
            JdbcClient service, Clock clock) {
        this.modules = modules.stream()
                .sorted(Comparator.comparingInt(module -> LAST.indexOf(module.section()))).toList();
        this.deletions = deletions;
        this.deletionLog = deletionLog;
        this.retention = retention;
        this.service = service;
        this.clock = clock;
    }

    /** One account that fails doesn't hold up the others. Returns how many failed. They stay unfinished. */
    int eraseAll(List<UUID> userIds) {
        deletionLog.folder();
        int failures = 0;
        for (UUID userId : userIds) {
            try {
                erase(userId);
            } catch (RuntimeException e) {
                failures++;
                log.error("An account could not be deleted completely and will be tried again: {}", ErrorSummary.of(e));
            }
        }
        log.info("Deleted {} of {} accounts", userIds.size() - failures, userIds.size());
        return failures;
    }

    private void erase(UUID userId) {
        deletionLog.remember(userId);
        modules.forEach(module -> module.delete(userId));
        List<String> left = tablesStillHolding(userId);
        if (!left.isEmpty()) {
            log.error("Rows of a deleted account are left in {}. Their PersonalData component must delete them", left);
            throw new IllegalStateException("Rows left behind");
        }
        deletions.complete(userId, clock.instant());
    }

    private List<String> tablesStillHolding(UUID userId) {
        List<String> withUser = service.sql("""
                SELECT table_name FROM information_schema.columns
                WHERE table_schema = DATABASE() AND column_name = 'user_id'""").query(String.class).list();
        List<String> left = new ArrayList<>();
        for (Table table : retention.tables(Schema.SERVICE)) {
            if (withUser.contains(table.name()) && !table.outlivesAccount()
                    && service.sql("SELECT EXISTS (SELECT 1 FROM " + table.name() + " WHERE user_id = ?)")
                            .param(Uuids.toBytes(userId)).query(Boolean.class).single()) {
                left.add(table.name());
            }
        }
        return left;
    }
}
