package app.alice.identity.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import app.alice.BackendTest;
import app.alice.Browser;
import app.alice.common.Purge;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/** Everything that expires, seen at chosen moments. */
@BackendTest
class SessionsTest {

    private static final Instant START = Instant.parse("2026-03-01T09:00:00Z");

    @Autowired
    @IdentityDb
    JdbcClient identity;

    @Autowired
    Identities identities;

    @Autowired
    IdentityValues values;

    @Autowired
    KeyedHash hash;

    @Autowired
    @Qualifier("oneTimeCodePurge")
    Purge codePurge;

    @Autowired
    @Qualifier("sessionPurge")
    Purge sessionPurge;

    @Test
    void aSessionEndsAfterThirtyDaysWithoutUse() {
        String token = sessionsAt(START).create(UUID.randomUUID());
        Instant end = START.plus(Duration.ofDays(30));

        assertThat(sessionsAt(end).use(token)).isEmpty();
        assertThat(sessionsAt(end.minusSeconds(1)).use(token)).isPresent();
        assertThat(sessionsAt(end).use(token)).isPresent();
    }

    @Test
    void aSessionInDailyUseEndsAfterNinetyDays() {
        UUID userId = UUID.randomUUID();
        String token = sessionsAt(START).create(userId);

        for (int day = 1; day < 90; day++) {
            assertThat(sessionsAt(START.plus(Duration.ofDays(day))).use(token)).get()
                    .returns(userId, Sessions.Session::userId).returns(START, Sessions.Session::authenticatedAt);
        }
        assertThat(sessionsAt(START.plus(Duration.ofDays(90))).use(token)).isEmpty();
    }

    @Test
    void useIsWrittenDownOnceAnHour() {
        UUID userId = UUID.randomUUID();
        identities.add(userId, EmailAddress.of(Browser.newAddress()), START);
        String token = sessionsAt(START).create(userId);

        sessionsAt(START.plus(Duration.ofMinutes(60))).use(token);
        assertThat(sessionsAt(START).of(userId).getFirst().lastUsedAt()).isEqualTo(START);
        assertThat(identities.before(START.plusSeconds(1))).contains(userId);

        Instant later = START.plus(Duration.ofMinutes(61));
        sessionsAt(later).use(token);
        assertThat(sessionsAt(START).of(userId).getFirst().lastUsedAt()).isEqualTo(later);
        assertThat(identities.before(START.plusSeconds(1))).doesNotContain(userId);
    }

    @Test
    void allSessionsOfAUserCanBeEnded() {
        Sessions sessions = sessionsAt(START);
        UUID userId = UUID.randomUUID();
        String phone = sessions.create(userId);
        String laptop = sessions.create(userId);
        String someoneElse = sessions.create(UUID.randomUUID());

        sessions.revokeAll(userId);

        assertThat(sessions.use(phone)).isEmpty();
        assertThat(sessions.use(laptop)).isEmpty();
        assertThat(sessions.use(someoneElse)).isPresent();
    }

    @Test
    void aCodeWorksForTenMinutes() {
        EmailAddress address = EmailAddress.of(Browser.newAddress());
        Instant end = START.plus(Duration.ofMinutes(10));
        String code = codesAt(START).issue(OneTimeCodes.Purpose.SIGN_IN, address.value(), address);

        assertThat(catchThrowable(
                () -> codesAt(end).redeem(OneTimeCodes.Purpose.SIGN_IN, address.value(), code))).isNotNull();
        assertThat(codesAt(end.minusMillis(1)).redeem(OneTimeCodes.Purpose.SIGN_IN, address.value(), code))
                .isEqualTo(address);
    }

    @Test
    void purgingRemovesOnlyWhatIsOlderThanTheLimit() {
        EmailAddress address = EmailAddress.of(Browser.newAddress());
        codesAt(START).issue(OneTimeCodes.Purpose.SIGN_IN, address.value(), address);
        UUID userId = UUID.randomUUID();
        sessionsAt(START).create(userId);
        Instant codeExpires = START.plus(Duration.ofMinutes(10));

        codePurge.purgeBefore(START);
        sessionPurge.purgeBefore(START);
        assertThat(codesOf(address)).isEqualTo(1);
        assertThat(sessionsAt(START).of(userId)).hasSize(1);

        codePurge.purgeBefore(codeExpires.plusMillis(1));
        sessionPurge.purgeBefore(START.plusMillis(1));
        assertThat(codesOf(address)).isZero();
        assertThat(sessionsAt(START).of(userId)).isEmpty();
    }

    @Test
    void rateLimitWindowsStartAgain() {
        assertThat(RateLimits.endOfWindow(START, Duration.ofMinutes(15))).isEqualTo(START.plus(Duration.ofMinutes(15)));
        assertThat(RateLimits.endOfWindow(START.minusMillis(1), Duration.ofMinutes(15))).isEqualTo(START);
    }

    private Sessions sessionsAt(Instant time) {
        return new Sessions(identity, identities, values, at(time));
    }

    private OneTimeCodes codesAt(Instant time) {
        return new OneTimeCodes(identity, hash, values, at(time));
    }

    private int codesOf(EmailAddress address) {
        return identity.sql("SELECT COUNT(*) FROM one_time_code WHERE holder = ?").param(address.value())
                .query(Integer.class).single();
    }

    private static Clock at(Instant time) {
        return Clock.fixed(time, ZoneOffset.UTC);
    }
}
