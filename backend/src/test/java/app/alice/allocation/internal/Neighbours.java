package app.alice.allocation.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import app.alice.account.Accounts;
import app.alice.account.Profile;
import app.alice.allocation.Allocations;
import app.alice.analytics.Analytics;
import app.alice.assessment.Assessments;
import app.alice.assessment.ScoreKey;
import app.alice.checkin.Checkins;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.event.EventListener;

import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.Mockito.mock;

/** Stands in for the modules that allocation asks, so that these tests don't depend on how those work. */
@TestConfiguration(proxyBeanMethods = false)
class Neighbours {

    @Bean
    @Primary
    Fakes fakes(MovableClock clock) {
        return new Fakes(clock);
    }

    /** Only the two methods that allocation calls. */
    @Bean
    @Primary
    Accounts accounts(Fakes fakes) {
        return mock(Accounts.class, delegatesTo(fakes));
    }

    @Bean
    @Primary
    MovableClock movableClock() {
        return new MovableClock();
    }

    static class MovableClock extends Clock {

        static final Instant START = Instant.parse("2026-01-05T09:00:00Z");
        private volatile Instant now = START;

        void set(Instant instant) {
            now = instant;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(now, zone);
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    static class Fakes implements Assessments, Checkins, Analytics {

        static final ZoneId LONDON = ZoneId.of("Europe/London");
        final Map<UUID, Person> people = new ConcurrentHashMap<>();
        final List<Allocations.PlanChanged> planChanges = new CopyOnWriteArrayList<>();
        final List<String> tracked = new CopyOnWriteArrayList<>();
        final Map<LocalDate, Integer> stressOn = new ConcurrentHashMap<>();
        volatile ZoneId zone = LONDON;
        private final Clock clock;

        Fakes(Clock clock) {
            this.clock = clock;
        }

        @EventListener
        void changed(Allocations.PlanChanged event) {
            planChanges.add(event);
        }

        List<Allocations.PlanChanged> planChangesOf(UUID userId) {
            return planChanges.stream().filter(change -> change.userId().equals(userId)).toList();
        }

        public Accounts.Account get(UUID userId) {
            Person person = people.get(userId);
            return new Accounts.Account(userId, MovableClock.START, zone, new Profile(1980, null, person.daysPerWeek(),
                    person.minutesPerDay(), person.willing(), person.bmi()));
        }

        public LocalDate today(UUID userId) {
            return LocalDate.ofInstant(clock.instant(), zone);
        }

        @Override
        public Map<ScoreKey, Integer> latestScores(UUID userId) {
            return people.get(userId).scores();
        }

        @Override
        public List<DatedScore> history(UUID userId, ScoreKey key) {
            return List.of();
        }

        @Override
        public List<Checkin> latest(UUID userId, int count) {
            return new ArrayList<>();
        }

        @Override
        public Optional<Checkin> on(UUID userId, LocalDate date) {
            return Optional.empty();
        }

        @Override
        public OptionalDouble averageStress(UUID userId, LocalDate from, LocalDate to) {
            return stressOn.entrySet().stream().filter(day -> !day.getKey().isBefore(from) && !day.getKey().isAfter(to))
                    .mapToInt(Map.Entry::getValue).average();
        }

        @Override
        public void track(UUID userId, String event, Map<String, ?> properties) {
            tracked.add(userId + " " + event);
        }
    }
}
