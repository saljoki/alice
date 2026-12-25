package app.alice.identity.internal;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

import app.alice.common.ApiException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Six-digit codes sent by email. Each holder has at most one that works. */
@Service
class OneTimeCodes {

    enum Purpose {
        SIGN_IN, EMAIL_CHANGE
    }

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcClient identity;
    private final KeyedHash hash;
    private final IdentityValues.Code values;
    private final Clock clock;

    OneTimeCodes(@IdentityDb JdbcClient identity, KeyedHash hash, IdentityValues values, Clock clock) {
        this.identity = identity;
        this.hash = hash;
        this.values = values.code();
        this.clock = clock;
    }

    /** Creates a code, which replaces the holder's previous one. */
    @Transactional("identityTransactionManager")
    public String issue(Purpose purpose, String holder, EmailAddress sentTo) {
        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        identity.sql("""
                        INSERT INTO one_time_code (purpose, holder, email, code_hash, tries_left, expires_at)
                        VALUES (?, ?, ?, ?, ?, ?) AS new
                        ON DUPLICATE KEY UPDATE email = new.email, code_hash = new.code_hash,
                            tries_left = new.tries_left, expires_at = new.expires_at""")
                .params(purpose.name(), holder, sentTo.value(), hash(purpose, holder, code), values.tries(),
                        Timestamp.from(clock.instant().plus(values.valid())))
                .update();
        return code;
    }

    /**
     * Uses up the code and returns the address it was sent to, which is now confirmed. Refuses with
     * {@code invalid_code} without saying whether the code was wrong, too old, used up or never sent.
     *
     * <p>The try is counted first. That also locks the row, so two requests can't both use the code, and guesses sent
     * at the same moment can't get around the limit.
     */
    @Transactional(transactionManager = "identityTransactionManager", noRollbackFor = ApiException.class)
    public EmailAddress redeem(Purpose purpose, String holder, String typed) {
        byte[] typedHash = hash(purpose, holder, typed.replaceAll("\\s", ""));
        Instant now = clock.instant();
        int counted = identity.sql("""
                        UPDATE one_time_code SET tries_left = tries_left - 1
                        WHERE purpose = ? AND holder = ? AND tries_left > 0 AND expires_at > ?""")
                .params(purpose.name(), holder, Timestamp.from(now)).update();
        Optional<Issued> issued = counted == 0 ? Optional.empty() : find(purpose, holder);
        if (issued.isEmpty() || !MessageDigest.isEqual(issued.get().codeHash(), typedHash)) {
            throw ApiException.invalid("invalid_code", "The code is wrong, too old or used up");
        }
        withdraw(purpose, holder);
        return issued.get().email();
    }

    /** Ends the holder's code, if there is one. The limits on new ones go on counting. */
    void withdraw(Purpose purpose, String holder) {
        identity.sql("DELETE FROM one_time_code WHERE purpose = ? AND holder = ?").params(purpose.name(), holder).update();
    }

    private Optional<Issued> find(Purpose purpose, String holder) {
        return identity.sql("SELECT email, code_hash FROM one_time_code WHERE purpose = ? AND holder = ?")
                .params(purpose.name(), holder)
                .query((row, n) -> new Issued(new EmailAddress(row.getString("email")), row.getBytes("code_hash")))
                .optional();
    }

    private byte[] hash(Purpose purpose, String holder, String code) {
        return hash.of("one_time_code", purpose.name(), holder, code);
    }

    private record Issued(EmailAddress email, byte[] codeHash) {
    }
}
