package app.alice.programme.internal;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import app.alice.account.Accounts;
import app.alice.account.Accounts.Account;
import app.alice.account.Profile;
import app.alice.allocation.Allocation;
import app.alice.allocation.Allocations;
import app.alice.assessment.Assessments;
import app.alice.assessment.Assessments.DatedScore;
import app.alice.assessment.ScoreKey;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The modules around this one, in memory, and a clock the test moves. */
class Neighbours {

    final MovableClock clock = new MovableClock();
    final Map<UUID, ZoneId> timeZones = new ConcurrentHashMap<>();
    final Map<UUID, Allocation> plans = new ConcurrentHashMap<>();
    private final Map<UUID, Map<ScoreKey, List<DatedScore>>> scores = new ConcurrentHashMap<>();

    final Accounts accounts = mock(Accounts.class);
    final Allocations allocations = mock(Allocations.class);
    final Assessments assessments = mock(Assessments.class);

    Neighbours() {
        when(accounts.get(any())).thenAnswer(call -> new Account(call.getArgument(0), Instant.EPOCH, zone(call.getArgument(0)),
                new Profile(1990, null, 5, 60, true, null)));
        when(accounts.today(any())).thenAnswer(call -> LocalDate.ofInstant(clock.instant(), zone(call.getArgument(0))));
        when(allocations.current(any())).thenAnswer(call -> Optional.ofNullable(plans.get(call.<UUID>getArgument(0))));
        when(assessments.history(any(), any())).thenAnswer(call -> scores.getOrDefault(call.<UUID>getArgument(0), Map.of())
                .getOrDefault(call.<ScoreKey>getArgument(1), List.of()));
    }

    private ZoneId zone(UUID userId) {
        return timeZones.getOrDefault(userId, ZoneId.of("Europe/London"));
    }

    void score(UUID userId, ScoreKey key, int value) {
        scores.computeIfAbsent(userId, id -> new EnumMap<>(ScoreKey.class)).computeIfAbsent(key, k -> new ArrayList<>())
                .add(new DatedScore(value, clock.instant()));
    }

    static class MovableClock extends Clock {

        private volatile Instant now = Instant.parse("2026-01-07T12:00:00Z");

        void set(Instant now) {
            this.now = now;
        }

        void forwardDays(int days) {
            now = now.plusSeconds(days * 86_400L);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(now, zone);
        }
    }
}
