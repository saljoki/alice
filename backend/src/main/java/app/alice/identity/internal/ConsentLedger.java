package app.alice.identity.internal;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import app.alice.common.Uuids;
import app.alice.identity.ConsentProof;
import app.alice.identity.Consents;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The consent records (D-32). Nothing changes an entry, and nothing removes one while it may be needed as proof. */
@Service
class ConsentLedger implements Consents, ConsentProof {

    /** Where the decision was made. The web app is the only client so far. */
    private static final String CHANNEL = "web";

    record Entry(Type type, boolean given, String wordingVersion, String channel, Instant decidedAt) {
    }

    private final JdbcClient identity;
    private final ConsentWordings wordings;
    private final Clock clock;

    ConsentLedger(@IdentityDb JdbcClient identity, ConsentWordings wordings, Clock clock) {
        this.identity = identity;
        this.wordings = wordings;
        this.clock = clock;
    }

    @Override
    public boolean given(UUID userId, Type type) {
        return latest(userId).stream().anyMatch(entry -> entry.type() == type && entry.given());
    }

    @Override
    public List<Choice> current(UUID userId) {
        return latest(userId).stream().map(entry -> new Choice(entry.type(), entry.given(), entry.wordingVersion())).toList();
    }

    @Override
    public List<Withdrawal> withdrawals(UUID userId) {
        return latest(userId).stream()
                .filter(entry -> !entry.given() && wordings.required().contains(entry.type()))
                .map(entry -> new Withdrawal(entry.type(), entry.decidedAt()))
                .sorted(Comparator.comparing(Withdrawal::at)).toList();
    }

    @Override
    public List<UUID> withdrawnUntil(Instant time) {
        return identity.sql("""
                        SELECT DISTINCT entry.user_id FROM consent_entry entry
                        JOIN account_identity USING (user_id)
                        WHERE NOT entry.given AND entry.decided_at <= :time AND entry.type IN (:required)
                          AND NOT EXISTS (SELECT 1 FROM consent_entry later
                              WHERE later.user_id = entry.user_id AND later.type = entry.type AND later.id > entry.id)""")
                .param("time", Timestamp.from(time))
                .param("required", wordings.required().stream().map(Type::name).toList())
                .query((row, n) -> Uuids.read(row, "user_id")).list();
    }

    /**
     * Records a decision. The same decision sent twice is one entry. Only agreeing depends on the wording: withdrawing
     * always works, and refers to the text the user had agreed to.
     */
    @Transactional("identityTransactionManager")
    public void decide(UUID userId, Type type, boolean given, String wordingVersion) {
        if (given) {
            wordings.requireCurrent(type, wordingVersion);
        }
        // Repeated requests wait for each other here.
        identity.sql("SELECT user_id FROM account_identity WHERE user_id = ? FOR UPDATE")
                .param(Uuids.toBytes(userId)).query().listOfRows();
        Optional<Entry> before = latest(userId).stream().filter(entry -> entry.type() == type).findFirst();
        String version = given ? wordingVersion : before.map(Entry::wordingVersion).orElse(wordings.current(type));
        if (before.isEmpty() || before.get().given() != given || !before.get().wordingVersion().equals(version)) {
            append(userId, new Choice(type, given, version), clock.instant());
        }
    }

    void append(UUID userId, Choice choice, Instant now) {
        identity.sql("""
                        INSERT INTO consent_entry (user_id, type, given, wording_version, channel, decided_at)
                        VALUES (?, ?, ?, ?, ?, ?)""")
                .params(Uuids.toBytes(userId), choice.type().name(), choice.given(), choice.wordingVersion(), CHANNEL,
                        Timestamp.from(now))
                .update();
    }

    @Override
    public void delete(UUID userId) {
        identity.sql("DELETE FROM consent_entry WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
    }

    /** The decision in force per type, in the order of {@link Consents.Type}. Types never decided on are absent. */
    List<Entry> latest(UUID userId) {
        Map<Type, Entry> latest = new EnumMap<>(Type.class);
        history(userId).forEach(entry -> latest.put(entry.type(), entry));
        return List.copyOf(latest.values());
    }

    /** Every decision, oldest first. */
    List<Entry> history(UUID userId) {
        return identity.sql("""
                        SELECT type, given, wording_version, channel, decided_at FROM consent_entry
                        WHERE user_id = ? ORDER BY id""")
                .param(Uuids.toBytes(userId))
                .query((row, n) -> new Entry(Type.valueOf(row.getString("type")), row.getBoolean("given"),
                        row.getString("wording_version"), row.getString("channel"),
                        row.getTimestamp("decided_at").toInstant()))
                .list();
    }
}
