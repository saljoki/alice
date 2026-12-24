package app.alice.identity;

import java.util.UUID;

/** The consent records that stay behind as proof when an account is deleted (D-63). */
public interface ConsentProof {

    /** Deletes them, once they have been kept long enough after the deletion. Safe to repeat. */
    void delete(UUID userId);
}
