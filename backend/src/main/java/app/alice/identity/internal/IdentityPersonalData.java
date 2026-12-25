package app.alice.identity.internal;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import app.alice.common.PersonalData;
import app.alice.common.Uuids;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class IdentityPersonalData implements PersonalData {

    record Export(@Nullable String email, @Nullable String newEmailToConfirm, @Nullable Instant signedUpAt,
            @Nullable Instant lastActiveAt, List<ConsentLedger.Entry> consentDecisions,
            List<OpenSession> openSessions) {
    }

    record OpenSession(Instant signedInAt, Instant lastUsedAt) {
    }

    private final JdbcClient identity;
    private final Identities identities;
    private final ConsentLedger ledger;
    private final Sessions sessions;

    IdentityPersonalData(@IdentityDb JdbcClient identity, Identities identities, ConsentLedger ledger, Sessions sessions) {
        this.identity = identity;
        this.identities = identities;
        this.ledger = ledger;
        this.sessions = sessions;
    }

    @Override
    public Set<String> tables() {
        return Set.of("account_identity", "one_time_code", "pending_signup", "user_session", "rate_limit", "consent_entry");
    }

    @Override
    public String section() {
        return "identity";
    }

    @Override
    public Object export(UUID userId) {
        var found = identities.find(userId);
        return new Export(found.map(known -> known.email().value()).orElse(null), newEmailToConfirm(userId),
                found.map(Identities.Identity::createdAt).orElse(null),
                found.map(Identities.Identity::lastActiveAt).orElse(null), ledger.history(userId),
                sessions.of(userId).stream()
                        .map(session -> new OpenSession(session.authenticatedAt(), session.lastUsedAt())).toList());
    }

    private @Nullable String newEmailToConfirm(UUID userId) {
        return identity.sql("SELECT email FROM one_time_code WHERE purpose = 'EMAIL_CHANGE' AND holder = ?")
                .param(userId.toString()).query(String.class).optional().orElse(null);
    }

    /** Keeps the consent records, as proof (D-63). Rate limits hold nothing readable and are purged within days. */
    @Override
    @Transactional("identityTransactionManager")
    public void delete(UUID userId) {
        identity.sql("""
                        DELETE FROM one_time_code WHERE (purpose = 'EMAIL_CHANGE' AND holder = :holder)
                            OR (purpose = 'SIGN_IN'
                                AND holder = (SELECT email FROM account_identity WHERE user_id = :userId))""")
                .params(Map.of("holder", userId.toString(), "userId", Uuids.toBytes(userId))).update();
        for (String table : List.of("pending_signup", "user_session", "account_identity")) {
            identity.sql("DELETE FROM " + table + " WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
        }
    }
}
