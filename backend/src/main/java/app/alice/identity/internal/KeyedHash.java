package app.alice.identity.internal;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * HMAC-SHA-256 for values that are easy to guess: six-digit codes, addresses and IP addresses. A copy of the database
 * is useless without the secret, which comes from the environment.
 */
@Component
class KeyedHash {

    private static final int MIN_SECRET_LENGTH = 32;

    private final SecretKeySpec key;

    KeyedHash(@Value("${alice.identity.secret}") String secret) {
        if (secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalArgumentException(
                    "alice.identity.secret needs at least " + MIN_SECRET_LENGTH + " random characters");
        }
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    /** The parts must not contain a line break, which separates them. */
    byte[] of(String... parts) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return mac.doFinal(String.join("\n", parts).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
