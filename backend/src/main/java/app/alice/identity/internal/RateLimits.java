package app.alice.identity.internal;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import app.alice.common.ApiException;
import app.alice.identity.internal.IdentityValues.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Counts uses in fixed windows, in the database, so that it also works with more than one instance. */
@Service
class RateLimits {

    private final JdbcClient identity;
    private final KeyedHash hash;
    private final Clock clock;

    RateLimits(@IdentityDb JdbcClient identity, KeyedHash hash, Clock clock) {
        this.identity = identity;
        this.hash = hash;
        this.clock = clock;
    }

    /** Counts one use, and refuses with {@code too_many_requests} if that is one too many. */
    @Transactional(transactionManager = "identityTransactionManager", propagation = Propagation.REQUIRES_NEW,
            noRollbackFor = ApiException.class)
    public void use(String what, List<Limit> limits, String who) {
        boolean tooMany = false;
        for (Limit limit : limits) {
            tooMany |= count(what, limit, who) > limit.max();
        }
        if (tooMany) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "too_many_requests", "Too many requests. Wait a while");
        }
    }

    private int count(String what, Limit limit, String who) {
        byte[] key = hash.of("rate_limit", what, String.valueOf(limit.perMinutes()), who);
        Timestamp windowEnd = Timestamp.from(endOfWindow(clock.instant(), Duration.ofMinutes(limit.perMinutes())));
        identity.sql("""
                        INSERT INTO rate_limit (key_hash, window_ends_at, used) VALUES (?, ?, 1)
                        ON DUPLICATE KEY UPDATE used = used + 1""")
                .params(key, windowEnd).update();
        return identity.sql("SELECT used FROM rate_limit WHERE key_hash = ? AND window_ends_at = ?")
                .params(key, windowEnd).query(Integer.class).single();
    }

    static Instant endOfWindow(Instant now, Duration window) {
        long seconds = window.toSeconds();
        return Instant.ofEpochSecond((Math.floorDiv(now.getEpochSecond(), seconds) + 1) * seconds);
    }
}
