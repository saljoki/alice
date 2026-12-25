package app.alice.privacy.internal;

import static app.alice.identity.UserNotices.Notice.INACTIVE_ACCOUNT_WILL_BE_DELETED;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import app.alice.BackendTest;
import app.alice.common.Purge;
import app.alice.common.Uuids;
import app.alice.identity.AccountAccess.Lock;
import app.alice.privacy.internal.Retention.Basis;
import app.alice.privacy.internal.Retention.Schema;
import app.alice.privacy.internal.Retention.Sensitivity;
import app.alice.privacy.internal.Retention.Table;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@BackendTest
class RetentionJobTest {

    @Autowired
    JdbcClient service;

    @Autowired
    Retention retention;

    private final FakeIdentity users = new FakeIdentity();
    private final List<String> purged = new ArrayList<>();
    private final UUID user = UUID.randomUUID();
    private DeletionStore store;

    @BeforeEach
    @AfterEach
    void clean() {
        store = new DeletionStore(service);
        service.sql("DELETE FROM account_deletion").update();
        service.sql("DELETE FROM inactivity_notice").update();
    }

    @Test
    void anUnusedAccountGetsNoticeAfter24MonthsAndIsDeletedAfterAnother30Days() {
        users.lastUse.put(user, Instant.parse("2025-03-01T10:00:00Z"));

        assertThat(run("2027-03-01T03:00:00Z")).isZero();
        assertThat(users.sent).isEmpty();

        run("2027-03-02T03:00:00Z");
        run("2027-03-03T03:00:00Z");
        assertThat(users.sent).containsExactly(INACTIVE_ACCOUNT_WILL_BE_DELETED + " " + user);

        run("2027-04-01T03:00:00Z");
        assertThat(store.unfinished()).isEmpty();

        run("2027-04-02T03:00:00Z");
        assertThat(store.unfinished()).containsExactly(user);
        assertThat(users.sent).hasSize(1);
    }

    @Test
    void whoSignsInOnceTheDeletionHasBegunFindsTheAccountLocked() {
        users.lastUse.put(user, Instant.parse("2025-03-01T10:00:00Z"));
        run("2027-03-02T03:00:00Z");
        assertThat(users.lock(user)).isEmpty();

        run("2027-04-02T03:00:00Z");

        // Otherwise someone could use Alice for days while delete-accounts fails, and then lose everything.
        assertThat(store.unfinished()).containsExactly(user);
        assertThat(users.lock(user)).contains(Lock.DELETION);
    }

    @Test
    void oneInactiveAccountThatFailsDoesNotHoldUpTheOthersOrTheRest() {
        UUID other = UUID.randomUUID();
        users.lastUse.put(user, Instant.parse("2025-03-01T10:00:00Z"));
        users.lastUse.put(other, Instant.parse("2025-03-01T10:00:00Z"));
        run("2027-03-02T03:00:00Z");
        users.failFor = user;
        store.start(other, Instant.parse("2021-01-01T03:00:00Z"));
        store.complete(other, Instant.parse("2021-01-01T03:00:00Z"));

        assertThat(run("2027-04-02T03:00:00Z")).isEqualTo(1);

        assertThat(users.lock(other)).contains(Lock.DELETION);
        assertThat(users.proofDeleted).containsExactly(other);
    }

    @Test
    void whoeverComesBackStartsOver() {
        users.lastUse.put(user, Instant.parse("2025-03-01T10:00:00Z"));
        run("2027-03-02T03:00:00Z");
        users.lastUse.put(user, Instant.parse("2027-03-10T10:00:00Z"));

        run("2027-05-01T03:00:00Z");
        assertThat(store.unfinished()).isEmpty();

        run("2029-03-11T03:00:00Z");
        assertThat(store.unfinished()).isEmpty();
        assertThat(users.sent).hasSize(2);
    }

    @Test
    void withoutANoticeNothingIsDeleted() {
        users.lastUse.put(user, Instant.parse("2025-03-01T10:00:00Z"));
        users.mailIsDown = true;

        assertThat(run("2027-03-02T03:00:00Z")).isEqualTo(1);
        assertThat(run("2027-06-02T03:00:00Z")).isEqualTo(1);
        assertThat(store.unfinished()).isEmpty();

        users.mailIsDown = false;
        assertThat(run("2027-06-03T03:00:00Z")).isZero();
        assertThat(store.unfinished()).isEmpty();
    }

    @Test
    void someoneWhoseDataIsAlreadyDueForDeletionGetsNoInactivityNotice() {
        users.lastUse.put(user, Instant.parse("2025-03-01T10:00:00Z"));
        users.deletionRequested.add(user);

        run("2027-03-02T03:00:00Z");

        assertThat(users.sent).isEmpty();
    }

    @Test
    void someoneWhoseDeletionStoppedHalfwayGetsNoNewNotice() {
        users.lastUse.put(user, Instant.parse("2025-03-01T10:00:00Z"));
        store.start(user, Instant.parse("2027-04-02T03:00:00Z"));

        run("2027-04-03T03:00:00Z");

        assertThat(users.sent).isEmpty();
    }

    @Test
    void proofOfConsentAndTheMarkerGoAfterSixYears() {
        store.start(user, Instant.parse("2027-03-08T03:00:00Z"));
        store.complete(user, Instant.parse("2027-03-08T03:00:00Z"));

        run("2033-03-08T03:00:00Z");
        assertThat(marked(user)).isTrue();
        assertThat(users.proofDeleted).isEmpty();

        run("2033-03-09T03:00:00Z");
        assertThat(marked(user)).isFalse();
        assertThat(users.proofDeleted).containsExactly(user);
    }

    @Test
    void everyTableWithALimitIsPurgedAndOneFailureDoesNotStopTheRest() {
        Retention limits = new Retention("draft", retention.limits(), List.of(
                table("no_component", "P1D"), table("broken", "P1D"), table("measure_response", "P12M"), table("account", "account_life")));

        int failures = job(limits, List.of(purge("broken", true), purge("measure_response", false)), "2028-02-29T03:00:00Z").run();

        assertThat(failures).isEqualTo(2);
        assertThat(purged).containsExactly("measure_response before 2027-02-28T00:00:00Z");
    }

    private boolean marked(UUID userId) {
        return service.sql("SELECT COUNT(*) FROM account_deletion WHERE user_id = ?").param(Uuids.toBytes(userId))
                .query(Integer.class).single() == 1;
    }

    private int run(String now) {
        return job(new Retention("draft", retention.limits(), List.of()), List.of(), now).run();
    }

    private RetentionJob job(Retention rules, List<Purge> purges, String now) {
        Clock clock = Clock.fixed(Instant.parse(now), ZoneOffset.UTC);
        return new RetentionJob(rules, purges, new InactiveAccounts(service, users, users, users, users, store, rules, clock), store, users, clock);
    }

    private static Table table(String name, String keep) {
        return new Table(name, Schema.SERVICE, "Something", Sensitivity.PERSONAL, Basis.CONTRACT, keep, "Deleted", null);
    }

    private Purge purge(String table, boolean fails) {
        return new Purge() {
            @Override
            public String table() {
                return table;
            }

            @Override
            public void purgeBefore(Instant limit) {
                if (fails) {
                    throw new IllegalStateException("broken");
                }
                purged.add(table + " before " + limit);
            }
        };
    }
}
