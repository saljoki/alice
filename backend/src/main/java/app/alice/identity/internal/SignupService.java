package app.alice.identity.internal;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import app.alice.common.ApiException;
import app.alice.common.Uuids;
import app.alice.identity.Consents.Choice;
import app.alice.identity.Signups;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Sign-ups between the confirmed address and the finished account. */
@Service
class SignupService implements Signups {

    private final JdbcClient identity;
    private final Identities identities;
    private final ConsentLedger ledger;
    private final ConsentWordings wordings;
    private final Sessions sessions;
    private final IdentityValues values;
    private final Clock clock;

    SignupService(@IdentityDb JdbcClient identity, Identities identities, ConsentLedger ledger, ConsentWordings wordings,
            Sessions sessions, IdentityValues values, Clock clock) {
        this.identity = identity;
        this.identities = identities;
        this.ledger = ledger;
        this.wordings = wordings;
        this.sessions = sessions;
        this.values = values;
        this.clock = clock;
    }

    /** Returns a new token. An address that started before keeps its reserved ID, and its old token stops working. */
    @Transactional("identityTransactionManager")
    public String start(EmailAddress confirmed) {
        String token = Tokens.create();
        identity.sql("""
                        INSERT INTO pending_signup (email, user_id, token_hash, expires_at) VALUES (?, ?, ?, ?) AS new
                        ON DUPLICATE KEY UPDATE token_hash = new.token_hash, expires_at = new.expires_at""")
                .params(confirmed.value(), Uuids.toBytes(UUID.randomUUID()), Tokens.hash(token),
                        Timestamp.from(clock.instant().plus(values.signup().valid())))
                .update();
        return token;
    }

    @Override
    public UUID reservedUserId(String signupToken, List<Choice> consents) {
        wordings.requireValidForSignup(consents);
        return pending("", signupToken).userId();
    }

    @Override
    @Transactional("identityTransactionManager")
    public String complete(String signupToken, List<Choice> consents) {
        wordings.requireValidForSignup(consents);
        // The lock makes a second request wait, and then find the work done.
        Pending signup = pending(" FOR UPDATE", signupToken);
        Optional<Identities.Identity> existing = identities.find(signup.email());
        if (existing.isEmpty()) {
            Instant now = clock.instant();
            try {
                identities.add(signup.userId(), signup.email(), now);
            } catch (DuplicateKeyException e) {
                throw invalidToken();
            }
            consents.forEach(choice -> ledger.append(signup.userId(), choice, now));
        } else if (!existing.get().userId().equals(signup.userId())) {
            throw invalidToken();
        }
        return SessionCookie.set(sessions.create(signup.userId()), values.session().absolute());
    }

    /**
     * Forgets a confirmed address at once, for someone who turned out to be too young (D-30). Only the sign-up goes: an
     * account that already exists stays. An unknown token changes nothing, so this can be repeated.
     */
    @Transactional("identityTransactionManager")
    public void abandon(String signupToken) {
        identity.sql("DELETE FROM pending_signup WHERE token_hash = ?").param(Tokens.hash(signupToken)).update();
    }

    @Override
    public List<UUID> neverFinished(List<UUID> userIds) {
        if (userIds.isEmpty()) {
            return List.of();
        }
        List<UUID> known = identity.sql("""
                        SELECT user_id FROM account_identity WHERE user_id IN (:ids)
                        UNION SELECT user_id FROM pending_signup WHERE user_id IN (:ids) AND expires_at > :now""")
                .param("ids", userIds.stream().map(Uuids::toBytes).toList())
                .param("now", Timestamp.from(clock.instant()))
                .query((row, n) -> Uuids.read(row, "user_id")).list();
        return userIds.stream().filter(userId -> !known.contains(userId)).toList();
    }

    private Pending pending(String lock, String token) {
        return identity.sql("SELECT user_id, email FROM pending_signup WHERE token_hash = ? AND expires_at > ?" + lock)
                .params(Tokens.hash(token), Timestamp.from(clock.instant()))
                .query((row, n) -> new Pending(Uuids.read(row, "user_id"), new EmailAddress(row.getString("email"))))
                .optional().orElseThrow(SignupService::invalidToken);
    }

    private static ApiException invalidToken() {
        return ApiException.invalid("invalid_signup_token", "The sign-up is unknown or too old. Confirm the address again");
    }

    private record Pending(UUID userId, EmailAddress email) {
    }
}
