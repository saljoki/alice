package app.alice.identity.internal;

import java.util.UUID;

import app.alice.common.ApiException;
import app.alice.common.Uuids;
import app.alice.identity.internal.OneTimeCodes.Purpose;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Changing the address of an account, once a code has proved that the new one belongs to the user. */
@Service
class EmailChanges {

    private final JdbcClient identity;
    private final TransactionTemplate transaction;
    private final Identities identities;
    private final OneTimeCodes codes;
    private final RateLimits rateLimits;
    private final IdentityValues.Limits limits;
    private final Sessions sessions;
    private final Emails emails;

    EmailChanges(@IdentityDb JdbcClient identity, @IdentityDb PlatformTransactionManager transactions,
            Identities identities, OneTimeCodes codes, RateLimits rateLimits, IdentityValues values, Sessions sessions,
            Emails emails) {
        this.identity = identity;
        this.transaction = new TransactionTemplate(transactions);
        this.identities = identities;
        this.codes = codes;
        this.rateLimits = rateLimits;
        this.limits = values.limits();
        this.sessions = sessions;
        this.emails = emails;
    }

    EmailAddress current(UUID userId) {
        return identities.find(userId).orElseThrow(() -> ApiException.notFound("User")).email();
    }

    /** Says nothing about whether the address already has an account: that comes out only once it is confirmed. */
    void sendCode(UUID userId, EmailAddress newEmail, String clientNetwork) {
        rateLimits.use("codes_per_client", limits.codesPerClient(), clientNetwork);
        rateLimits.use("codes_per_address", limits.codesPerAddress(), newEmail.value());
        emails.sendEmailChangeCode(newEmail, codes.issue(Purpose.EMAIL_CHANGE, userId.toString(), newEmail));
    }

    /** Changes the address and replaces every session with a new one for this browser. */
    Changed confirm(UUID userId, String code, String clientNetwork) {
        rateLimits.use("tries_per_client", limits.triesPerClient(), clientNetwork);
        EmailAddress newEmail = codes.redeem(Purpose.EMAIL_CHANGE, userId.toString(), code);
        EmailAddress formerEmail = current(userId);
        String sessionToken = transaction.execute(status -> {
            try {
                identities.changeEmail(userId, newEmail);
            } catch (DuplicateKeyException e) {
                throw ApiException.conflict("email_in_use", "Another account uses this address");
            }
            // Whoever signs up with the former address from now on must get an ID of their own.
            identity.sql("DELETE FROM pending_signup WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
            sessions.revokeAll(userId);
            return sessions.create(userId);
        });
        if (!formerEmail.equals(newEmail)) {
            tellFormerAddress(formerEmail);
        }
        return new Changed(newEmail, sessionToken);
    }

    private void tellFormerAddress(EmailAddress formerEmail) {
        try {
            emails.sendEmailChanged(formerEmail);
        } catch (ApiException e) {
            // Already logged. The change itself has worked, so the user must not be told otherwise.
        }
    }

    record Changed(EmailAddress email, String sessionToken) {
    }
}
