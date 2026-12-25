package app.alice.privacy.internal;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import app.alice.account.Accounts;
import app.alice.identity.AccountAccess;
import app.alice.identity.ConsentProof;
import app.alice.identity.LastUse;
import app.alice.identity.UserNotices;

/** Stands in for the modules account and identity, so that a test controls people, time and failures. */
class FakeIdentity implements Accounts, AccountAccess, LastUse, UserNotices, ConsentProof {

    static final LocalDate DELETION_DAY = LocalDate.of(2027, 3, 29);

    final Set<UUID> deletionRequested = new HashSet<>();
    final List<UUID> due = new ArrayList<>();
    final Map<UUID, Instant> lastUse = new HashMap<>();
    final List<String> sent = new ArrayList<>();
    final List<UUID> proofDeleted = new ArrayList<>();
    boolean mailIsDown;
    UUID failFor;

    @Override
    public LocalDate requestDeletion(UUID userId) {
        deletionRequested.add(userId);
        return DELETION_DAY;
    }

    @Override
    public List<UUID> dueForDeletion() {
        return List.copyOf(due);
    }

    @Override
    public Optional<Lock> lock(UUID userId) {
        if (userId.equals(failFor)) {
            throw new IllegalStateException("broken");
        }
        return deletionRequested.contains(userId) ? Optional.of(Lock.DELETION) : Optional.empty();
    }

    @Override
    public List<UUID> before(Instant time) {
        return lastUse.keySet().stream().filter(user -> lastUse.get(user).isBefore(time)).toList();
    }

    @Override
    public void send(UUID userId, Notice notice) {
        if (mailIsDown) {
            throw new IllegalStateException("mail is down");
        }
        sent.add(notice + " " + userId);
    }

    @Override
    public void delete(UUID userId) {
        proofDeleted.add(userId);
    }

    @Override
    public Account get(UUID userId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public LocalDate today(UUID userId) {
        throw new UnsupportedOperationException();
    }
}
