package app.alice.identity.internal;

import java.sql.Timestamp;
import java.time.Instant;

import app.alice.common.Purge;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Expired rows don't work anyway. Purging them only keeps old addresses from piling up. */
@Configuration(proxyBeanMethods = false)
class IdentityPurges {

    @Bean
    Purge oneTimeCodePurge(@IdentityDb JdbcClient identity) {
        return new ExpiredRows(identity, "one_time_code", "expires_at");
    }

    @Bean
    Purge pendingSignupPurge(@IdentityDb JdbcClient identity) {
        return new ExpiredRows(identity, "pending_signup", "expires_at");
    }

    @Bean
    Purge rateLimitPurge(@IdentityDb JdbcClient identity) {
        return new ExpiredRows(identity, "rate_limit", "window_ends_at");
    }

    /** The period for this table must be {@code session.absoluteDays} or longer. */
    @Bean
    Purge sessionPurge(@IdentityDb JdbcClient identity) {
        return new ExpiredRows(identity, "user_session", "authenticated_at");
    }

    private record ExpiredRows(JdbcClient identity, String table, String column) implements Purge {

        @Override
        public void purgeBefore(Instant limit) {
            identity.sql("DELETE FROM " + table + " WHERE " + column + " < ?").param(Timestamp.from(limit)).update();
        }
    }
}
