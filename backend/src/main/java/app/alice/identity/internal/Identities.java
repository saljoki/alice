package app.alice.identity.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import app.alice.common.Uuids;
import app.alice.identity.LastUse;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Which address belongs to which internal ID. */
@Repository
class Identities implements LastUse {

    record Identity(UUID userId, EmailAddress email, Instant createdAt, Instant lastActiveAt) {
    }

    private final JdbcClient identity;

    Identities(@IdentityDb JdbcClient identity) {
        this.identity = identity;
    }

    Optional<Identity> find(UUID userId) {
        return identity.sql("SELECT user_id, email, created_at, last_active_at FROM account_identity WHERE user_id = ?")
                .param(Uuids.toBytes(userId)).query(Identities::read).optional();
    }

    Optional<Identity> find(EmailAddress email) {
        return identity.sql("SELECT user_id, email, created_at, last_active_at FROM account_identity WHERE email = ?")
                .param(email.value()).query(Identities::read).optional();
    }

    /** Fails with a {@code DuplicateKeyException} if either the ID or the address already exists. */
    void add(UUID userId, EmailAddress email, Instant now) {
        identity.sql("INSERT INTO account_identity (user_id, email, created_at, last_active_at) VALUES (?, ?, ?, ?)")
                .params(Uuids.toBytes(userId), email.value(), Timestamp.from(now), Timestamp.from(now)).update();
    }

    /** Fails with a {@code DuplicateKeyException} if the address belongs to someone else. */
    void changeEmail(UUID userId, EmailAddress email) {
        identity.sql("UPDATE account_identity SET email = ? WHERE user_id = ?")
                .params(email.value(), Uuids.toBytes(userId)).update();
    }

    void markActive(UUID userId, Instant now) {
        identity.sql("UPDATE account_identity SET last_active_at = ? WHERE user_id = ?")
                .params(Timestamp.from(now), Uuids.toBytes(userId)).update();
    }

    @Override
    public List<UUID> before(Instant time) {
        return identity.sql("SELECT user_id FROM account_identity WHERE last_active_at < ? ORDER BY last_active_at")
                .param(Timestamp.from(time)).query((row, n) -> Uuids.read(row, "user_id")).list();
    }

    private static Identity read(ResultSet row, int n) throws SQLException {
        return new Identity(Uuids.read(row, "user_id"), new EmailAddress(row.getString("email")),
                row.getTimestamp("created_at").toInstant(), row.getTimestamp("last_active_at").toInstant());
    }
}
