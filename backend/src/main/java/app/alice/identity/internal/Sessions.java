package app.alice.identity.internal;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import app.alice.common.Uuids;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Signed-in browsers. Kept in the database, so that any of them can be signed out at once. */
@Service
class Sessions {

    record Session(UUID userId, Instant authenticatedAt, Instant lastUsedAt) {
    }

    private final JdbcClient identity;
    private final Identities identities;
    private final IdentityValues.Session values;
    private final Clock clock;

    Sessions(@IdentityDb JdbcClient identity, Identities identities, IdentityValues values, Clock clock) {
        this.identity = identity;
        this.identities = identities;
        this.values = values.session();
        this.clock = clock;
    }

    /** Returns the token of a new session. */
    @Transactional("identityTransactionManager")
    public String create(UUID userId) {
        String token = Tokens.create();
        Instant now = clock.instant();
        identity.sql("INSERT INTO user_session (token_hash, user_id, authenticated_at, last_used_at) VALUES (?, ?, ?, ?)")
                .params(Tokens.hash(token), Uuids.toBytes(userId), Timestamp.from(now), Timestamp.from(now)).update();
        identities.markActive(userId, now);
        return token;
    }

    /** The session, unless it has expired. */
    @Transactional("identityTransactionManager")
    public Optional<Session> use(String token) {
        Instant now = clock.instant();
        Optional<Session> found = identity.sql("""
                        SELECT user_id, authenticated_at, last_used_at FROM user_session
                        WHERE token_hash = ? AND authenticated_at > ? AND last_used_at > ?""")
                .params(Tokens.hash(token), Timestamp.from(now.minus(values.absolute())),
                        Timestamp.from(now.minus(values.idle())))
                .query((row, n) -> new Session(Uuids.read(row, "user_id"),
                        row.getTimestamp("authenticated_at").toInstant(), row.getTimestamp("last_used_at").toInstant()))
                .optional();
        found.filter(session -> session.lastUsedAt().isBefore(now.minus(values.touch()))).ifPresent(session -> {
            identity.sql("UPDATE user_session SET last_used_at = ? WHERE token_hash = ?")
                    .params(Timestamp.from(now), Tokens.hash(token)).update();
            identities.markActive(session.userId(), now);
        });
        return found;
    }

    List<Session> of(UUID userId) {
        return identity.sql("""
                        SELECT authenticated_at, last_used_at FROM user_session WHERE user_id = ?
                        ORDER BY authenticated_at""")
                .param(Uuids.toBytes(userId))
                .query((row, n) -> new Session(userId, row.getTimestamp("authenticated_at").toInstant(),
                        row.getTimestamp("last_used_at").toInstant()))
                .list();
    }

    /** Signs out. A sign-up token works for an hour, so it goes too, or it would sign the same person in again. */
    @Transactional("identityTransactionManager")
    public void revoke(String token) {
        identity.sql("DELETE FROM pending_signup WHERE user_id = (SELECT user_id FROM user_session WHERE token_hash = ?)")
                .param(Tokens.hash(token)).update();
        identity.sql("DELETE FROM user_session WHERE token_hash = ?").param(Tokens.hash(token)).update();
    }

    /** Also ends a sign-up token, as {@link #revoke} does. */
    @Transactional("identityTransactionManager")
    public void revokeAll(UUID userId) {
        identity.sql("DELETE FROM pending_signup WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
        identity.sql("DELETE FROM user_session WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
    }
}
