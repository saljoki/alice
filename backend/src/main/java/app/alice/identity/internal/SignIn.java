package app.alice.identity.internal;

import java.util.Optional;

import app.alice.identity.internal.OneTimeCodes.Purpose;
import org.springframework.stereotype.Service;

/**
 * Sign-in with a code sent by email (D-19). A known and an unknown address go through exactly the same steps until the
 * code has proved that the address is theirs, so nobody can find out who uses Alice.
 */
@Service
class SignIn {

    /** Either a session, or a token to finish signing up with. */
    sealed interface Result {
    }

    record Known(String sessionToken) implements Result {
    }

    record New(String signupToken) implements Result {
    }

    private final OneTimeCodes codes;
    private final RateLimits rateLimits;
    private final IdentityValues.Limits limits;
    private final Identities identities;
    private final Sessions sessions;
    private final SignupService signups;
    private final Emails emails;

    SignIn(OneTimeCodes codes, RateLimits rateLimits, IdentityValues values, Identities identities, Sessions sessions,
            SignupService signups, Emails emails) {
        this.codes = codes;
        this.rateLimits = rateLimits;
        this.limits = values.limits();
        this.identities = identities;
        this.sessions = sessions;
        this.signups = signups;
        this.emails = emails;
    }

    void sendCode(EmailAddress email, String clientNetwork) {
        rateLimits.use("codes_per_client", limits.codesPerClient(), clientNetwork);
        rateLimits.use("codes_per_address", limits.codesPerAddress(), email.mailbox());
        emails.sendSignInCode(email, codes.issue(Purpose.SIGN_IN, email.value(), email));
    }

    /** @param formerSession the session this browser had, which the new one replaces */
    Result verify(EmailAddress typed, String code, String clientNetwork, Optional<String> formerSession) {
        rateLimits.use("tries_per_client", limits.triesPerClient(), clientNetwork);
        EmailAddress email = codes.redeem(Purpose.SIGN_IN, typed.value(), code);
        formerSession.ifPresent(sessions::revoke);
        return identities.find(email)
                .<Result>map(known -> new Known(sessions.create(known.userId())))
                .orElseGet(() -> new New(signups.start(email)));
    }
}
