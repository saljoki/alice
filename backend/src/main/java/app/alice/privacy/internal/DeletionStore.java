package app.alice.privacy.internal;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import app.alice.common.Uuids;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The {@code account_deletion} table: deletions that have begun, and the markers of those that are done. */
@Repository
class DeletionStore {

    private final JdbcClient service;

    DeletionStore(JdbcClient service) {
        this.service = service;
    }

    /** From here on the deletion is certain, whatever happens to the records of the other modules. */
    void start(UUID userId, Instant now) {
        service.sql("INSERT INTO account_deletion (user_id, started_at) VALUES (?, ?) ON DUPLICATE KEY UPDATE user_id = user_id")
                .params(Uuids.toBytes(userId), Timestamp.from(now)).update();
    }

    List<UUID> unfinished() {
        return service.sql("SELECT user_id FROM account_deletion WHERE completed_at IS NULL ORDER BY started_at")
                .query((row, number) -> Uuids.read(row, "user_id")).list();
    }

    /** A replay of a deletion that was already done keeps its day. */
    void complete(UUID userId, Instant now) {
        service.sql("UPDATE account_deletion SET completed_at = ? WHERE user_id = ? AND completed_at IS NULL")
                .params(Timestamp.from(now), Uuids.toBytes(userId)).update();
    }

    List<UUID> completedBefore(Instant limit) {
        return service.sql("SELECT user_id FROM account_deletion WHERE completed_at < ?")
                .param(Timestamp.from(limit)).query((row, number) -> Uuids.read(row, "user_id")).list();
    }

    void forget(UUID userId) {
        service.sql("DELETE FROM account_deletion WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
    }
}
