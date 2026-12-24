package app.alice.identity.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import app.alice.BackendTest;
import app.alice.Browser;
import app.alice.common.ApiException;
import app.alice.identity.Consents.Choice;
import app.alice.identity.Consents.Type;
import app.alice.identity.Consents.Withdrawal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@BackendTest
class ConsentLedgerTest {

    private static final Instant START = Instant.parse("2026-02-01T10:00:00Z");
    private static final String SERVICE = "service-draft-1";
    private static final String HEALTH = "health-draft-1";

    @Autowired
    @IdentityDb
    JdbcClient identity;

    @Autowired
    Identities identities;

    @Autowired
    ConsentWordings wordings;

    @Autowired
    IdentityPersonalData personalData;

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void addUser() {
        identities.add(userId, EmailAddress.of(Browser.newAddress()), START);
    }

    @Test
    void everyChangeOfMindIsKeptAndTheLastOneCounts() {
        onDay(0).decide(userId, Type.REMINDERS, true, "reminders-draft-1");
        onDay(1).decide(userId, Type.REMINDERS, false, "whatever the client says");
        onDay(1).decide(userId, Type.REMINDERS, false, "reminders-draft-1");
        assertThat(onDay(1).given(userId, Type.REMINDERS)).isFalse();
        onDay(2).decide(userId, Type.REMINDERS, true, "reminders-draft-1");
        assertThat(onDay(2).given(userId, Type.REMINDERS)).isTrue();

        assertThat(onDay(2).current(userId)).containsExactly(new Choice(Type.REMINDERS, true, "reminders-draft-1"));
        assertThat(onDay(2).history(userId)).containsExactly(
                new ConsentLedger.Entry(Type.REMINDERS, true, "reminders-draft-1", "web", START),
                new ConsentLedger.Entry(Type.REMINDERS, false, "reminders-draft-1", "web", START.plus(Duration.ofDays(1))),
                new ConsentLedger.Entry(Type.REMINDERS, true, "reminders-draft-1", "web", START.plus(Duration.ofDays(2))));
    }

    @Test
    void agreeingToAnOldTextIsRefused() {
        assertThatThrownBy(() -> onDay(0).decide(userId, Type.SERVICE, true, "service-draft-0"))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.code()).isEqualTo("invalid_wording_version"));
        assertThat(onDay(0).history(userId)).isEmpty();
    }

    @Test
    void withdrawalsCountFromTheLastTimeConsentWasWithdrawn() {
        onDay(0).decide(userId, Type.SERVICE, true, SERVICE);
        onDay(0).decide(userId, Type.HEALTH_DATA, true, HEALTH);
        onDay(1).decide(userId, Type.HEALTH_DATA, false, HEALTH);
        onDay(2).decide(userId, Type.HEALTH_DATA, true, HEALTH);
        assertThat(onDay(2).withdrawals(userId)).isEmpty();

        onDay(3).decide(userId, Type.HEALTH_DATA, false, HEALTH);
        onDay(4).decide(userId, Type.HEALTH_DATA, false, HEALTH);
        onDay(5).decide(userId, Type.SERVICE, false, SERVICE);
        onDay(6).decide(userId, Type.REMINDERS, false, "reminders-draft-1");

        assertThat(onDay(6).withdrawals(userId)).containsExactly(
                new Withdrawal(Type.HEALTH_DATA, START.plus(Duration.ofDays(3))),
                new Withdrawal(Type.SERVICE, START.plus(Duration.ofDays(5))));
        assertThat(onDay(6).withdrawnUntil(START.plus(Duration.ofDays(3)).minusMillis(1))).doesNotContain(userId);
        assertThat(onDay(6).withdrawnUntil(START.plus(Duration.ofDays(3)))).containsOnlyOnce(userId);
        assertThat(onDay(6).withdrawnUntil(START.plus(Duration.ofDays(9)))).containsOnlyOnce(userId);
    }

    @Test
    void deletingAUserKeepsOnlyTheProofOfConsent() {
        onDay(0).decide(userId, Type.SERVICE, true, SERVICE);
        onDay(1).decide(userId, Type.SERVICE, false, SERVICE);
        List<ConsentLedger.Entry> proof = onDay(1).history(userId);

        personalData.delete(userId);
        personalData.delete(userId);

        assertThat(identities.find(userId)).isEmpty();
        assertThat(onDay(1).history(userId)).isEqualTo(proof).hasSize(2);
        assertThat(onDay(1).withdrawnUntil(START.plus(Duration.ofDays(9)))).doesNotContain(userId);
    }

    @Test
    void theProofCanBeDeletedLater() {
        onDay(0).decide(userId, Type.SERVICE, true, SERVICE);

        onDay(1).delete(userId);

        assertThat(onDay(0).history(userId)).isEmpty();
    }

    private ConsentLedger onDay(int day) {
        return new ConsentLedger(identity, wordings, Clock.fixed(START.plus(Duration.ofDays(day)), ZoneOffset.UTC));
    }
}
