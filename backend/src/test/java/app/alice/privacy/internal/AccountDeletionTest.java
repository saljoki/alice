package app.alice.privacy.internal;

import static app.alice.identity.UserNotices.Notice.ACCOUNT_DELETION_REQUESTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import app.alice.BackendTest;
import app.alice.TestUsers;
import app.alice.common.PersonalData;
import app.alice.common.Uuids;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Deletion, crashes and restore on the real service database. When an account becomes due is tested in module account. */
@BackendTest
class AccountDeletionTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-03-29T03:00:00Z"), ZoneOffset.UTC);

    @Autowired
    JdbcClient service;

    @Autowired
    Retention retention;

    @TempDir
    Path outsideTheDatabase;

    private final FakeIdentity users = new FakeIdentity();
    private final List<String> deletedInOrder = new ArrayList<>();
    private final FakeModule identity = new FakeModule("identity");
    private final FakeModule account = new FakeModule("account");
    private final FakeModule checkins = new FakeModule("checkins");
    private DeletionStore store;
    private UUID user;

    @BeforeEach
    @AfterEach
    void emptyTheQueue() {
        service.sql("DELETE FROM account_deletion").update();
    }

    @BeforeEach
    void createUser() {
        store = new DeletionStore(service);
        user = TestUsers.create(service);
    }

    @Test
    void aRequestLocksAndConfirmsOnce() {
        DeletionService requests = new DeletionService(users, users, users);

        assertThat(requests.request(user)).isEqualTo(FakeIdentity.DELETION_DAY);
        assertThat(requests.request(user)).isEqualTo(FakeIdentity.DELETION_DAY);

        assertThat(users.deletionRequested).containsExactly(user);
        assertThat(users.sent).containsExactly(ACCOUNT_DELETION_REQUESTED + " " + user);
    }

    @Test
    void theRequestCountsEvenWhenTheReceiptCannotBeSent() {
        users.mailIsDown = true;

        assertThat(new DeletionService(users, users, users).request(user)).isEqualTo(FakeIdentity.DELETION_DAY);
        assertThat(users.deletionRequested).containsExactly(user);
    }

    @Test
    void deletesOnlyWhoIsDueAndKeepsTheMarker() {
        UUID other = TestUsers.create(service);
        users.due.add(user);

        assertThat(job().run()).isZero();

        assertThat(accountExists(user)).isFalse();
        assertThat(accountExists(other)).isTrue();
        assertThat(completed(user)).isTrue();
        assertThat(deletedInOrder).containsExactly("checkins", "account", "identity");
    }

    @Test
    void aCrashAtAnyPointIsFinishedByTheNextRun() {
        for (FakeModule crashing : List.of(checkins, account, identity)) {
            for (boolean afterDeleting : new boolean[] {false, true}) {
                UUID someone = TestUsers.create(service);
                users.due.add(someone);
                crashing.crash = afterDeleting ? Crash.AFTER : Crash.BEFORE;

                assertThat(job().run()).isEqualTo(1);
                assertThat(completed(someone)).isFalse();
                if (crashing == checkins) {
                    assertThat(accountExists(someone)).as("The account row keeps the account locked").isTrue();
                }

                // The records that made the account due may be among those already deleted.
                users.due.clear();
                crashing.crash = Crash.NONE;
                assertThat(job().run()).isZero();
                assertThat(accountExists(someone)).isFalse();
                assertThat(completed(someone)).isTrue();
            }
        }
    }

    @Test
    void oneFailingAccountDoesNotHoldUpTheOthers() {
        UUID other = TestUsers.create(service);
        users.due.addAll(List.of(user, other));
        checkins.crash = Crash.BEFORE;
        checkins.crashOnlyFor = user;

        assertThat(job().run()).isEqualTo(1);
        assertThat(accountExists(user)).isTrue();
        assertThat(accountExists(other)).isFalse();
    }

    @Test
    void isNotDoneWhileAnyTableStillHoldsTheUser() {
        users.due.add(user);
        account.forgetsItsRows = true;

        assertThat(job().run()).isEqualTo(1);
        assertThat(completed(user)).isFalse();
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void nothingIsDeletedWhileDeletionsCannotBeRememberedOutsideTheDatabase(CapturedOutput output) {
        users.due.add(user);
        for (String folder : List.of("", outsideTheDatabase.resolve("missing").toString())) {
            AccountEraser eraser = new AccountEraser(List.of(account), store, new DeletionLog(folder), retention, service, CLOCK);

            assertThatIllegalStateException().isThrownBy(() -> eraser.eraseAll(List.of(user)));
        }
        assertThat(accountExists(user)).isTrue();
        assertThat(output).contains("alice.privacy.deletion-log must name an existing folder");
    }

    @Test
    void afterARestoreTheDeletedStayDeleted() {
        UUID kept = TestUsers.create(service);
        users.due.add(user);
        job().run();

        // The backup is from before the deletion: the account is back, and the marker is gone.
        service.sql("DELETE FROM account_deletion").update();
        service.sql("UPDATE account SET user_id = ? WHERE user_id = ?")
                .params(Uuids.toBytes(user), Uuids.toBytes(TestUsers.create(service))).update();
        users.due.clear();
        ReplayDeletionsJob replay = new ReplayDeletionsJob(store, new DeletionLog(outsideTheDatabase.toString()), eraser(), CLOCK);

        assertThat(replay.run()).isZero();
        assertThat(replay.run()).isZero();
        assertThat(accountExists(user)).isFalse();
        assertThat(accountExists(kept)).isTrue();
        assertThat(completed(user)).isTrue();
    }

    @Test
    void aReplayKeepsTheDayOfADeletionThatTheBackupAlreadyContains() {
        Instant deletedOn = Instant.parse("2027-03-01T03:00:00Z");
        store.start(user, deletedOn);
        store.complete(user, deletedOn);
        DeletionLog log = new DeletionLog(outsideTheDatabase.toString());
        log.remember(user);

        assertThat(new ReplayDeletionsJob(store, log, eraser(), CLOCK).run()).isZero();

        assertThat(accountExists(user)).isFalse();
        // The six years for which proof is kept count from this day.
        assertThat(store.completedBefore(deletedOn.plusSeconds(1))).containsExactly(user);
    }

    private DeleteAccountsJob job() {
        return new DeleteAccountsJob(users, store, eraser(), CLOCK);
    }

    private AccountEraser eraser() {
        return new AccountEraser(List.of(identity, account, checkins), store, new DeletionLog(outsideTheDatabase.toString()),
                retention, service, CLOCK);
    }

    private boolean completed(UUID userId) {
        return service.sql("SELECT completed_at IS NOT NULL FROM account_deletion WHERE user_id = ?")
                .param(Uuids.toBytes(userId)).query(Boolean.class).single();
    }

    private boolean accountExists(UUID userId) {
        return service.sql("SELECT COUNT(*) FROM account WHERE user_id = ?").param(Uuids.toBytes(userId))
                .query(Integer.class).single() == 1;
    }

    private enum Crash {
        NONE, BEFORE, AFTER
    }

    /** {@code account} deletes the account row. The others only take part. */
    private class FakeModule implements PersonalData {

        private final String section;
        private Crash crash = Crash.NONE;
        private UUID crashOnlyFor;
        private boolean forgetsItsRows;

        FakeModule(String section) {
            this.section = section;
        }

        @Override
        public Set<String> tables() {
            return Set.of();
        }

        @Override
        public String section() {
            return section;
        }

        @Override
        public Object export(UUID userId) {
            return List.of();
        }

        @Override
        public void delete(UUID userId) {
            boolean crashes = crashOnlyFor == null || crashOnlyFor.equals(userId);
            if (crash == Crash.BEFORE && crashes) {
                throw new IllegalStateException("crash");
            }
            if (section.equals("account") && !forgetsItsRows) {
                service.sql("DELETE FROM account WHERE user_id = ?").param(Uuids.toBytes(userId)).update();
            }
            deletedInOrder.add(section);
            if (crash == Crash.AFTER && crashes) {
                throw new IllegalStateException("crash");
            }
        }
    }
}
