package app.alice.checkin.internal;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import app.alice.account.Accounts;
import app.alice.analytics.Analytics;
import app.alice.checkin.Checkins.Checkin;
import app.alice.common.ApiException;
import app.alice.config.ConfigFiles;
import app.alice.safety.RecentStress;
import app.alice.safety.Safety;
import app.alice.safety.SafetyNotice;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CheckinService implements RecentStress {

    private final CheckinRepository repository;
    private final Accounts accounts;
    private final Safety safety;
    private final Analytics analytics;
    private final Clock clock;
    private final CheckinDays days;

    CheckinService(CheckinRepository repository, Accounts accounts, Safety safety, Analytics analytics,
            ConfigFiles configFiles, Clock clock) {
        this.repository = repository;
        this.accounts = accounts;
        this.safety = safety;
        this.analytics = analytics;
        this.clock = clock;
        this.days = new CheckinDays(configFiles.load("checkin.yaml", CheckinFile.class));
    }

    /** Safe to repeat, and safe when saves arrive late or out of order. */
    @Transactional
    public Saved save(UUID userId, Checkin entered, Instant enteredAt) {
        if (!repository.lockUser(userId)) {
            throw ApiException.notFound("Account");
        }
        Instant now = clock.instant();
        if (!days.accepts(entered.date(), enteredAt, now, accounts.get(userId).timeZone())) {
            throw ApiException.invalid("invalid_date", "A check-in can only be saved for the day it was made on");
        }
        // A clock that runs ahead must not make this entry win over later ones.
        Instant recordedAt = enteredAt.isAfter(now) ? now : enteredAt;
        boolean firstOfTheDay = repository.on(userId, entered.date()).isEmpty();
        repository.save(userId, entered, recordedAt, now);
        if (firstOfTheDay) {
            analytics.track(userId, "checkin_completed", Map.of());
        }
        SafetyNotice notice = safety.afterCheckin(userId, enteredAt, this).orElse(null);
        return new Saved(repository.on(userId, entered.date()).orElseThrow(), notice);
    }

    /** The latest days up to today, oldest first. A day without a check-in is there too, so that gaps show (D-61). */
    @Transactional(readOnly = true)
    public Trend trend(UUID userId, int dayCount) {
        LocalDate today = accounts.today(userId);
        LocalDate first = today.minusDays(dayCount - 1);
        Map<LocalDate, Checkin> byDate = repository.between(userId, first, today).stream()
                .collect(Collectors.toMap(Checkin::date, Function.identity()));
        return new Trend(today, first.datesUntil(today.plusDays(1)).map(date -> new Day(date, byDate.get(date))).toList());
    }

    @Override
    public List<Integer> newestFirst(UUID userId, int count) {
        return repository.latest(userId, count).stream().map(Checkin::stress).toList();
    }

    record Saved(Checkin checkin, @Nullable SafetyNotice safety) {
    }

    record Trend(LocalDate today, List<Day> days) {
    }

    record Day(LocalDate date, @Nullable Checkin checkin) {
    }
}
