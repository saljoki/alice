package app.alice.account.internal;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import app.alice.account.Accounts;
import app.alice.account.Profile;
import app.alice.account.Profile.Sex;
import app.alice.analytics.Analytics;
import app.alice.common.ApiException;
import app.alice.config.Release;
import app.alice.identity.AccountAccess;
import app.alice.identity.Consents;
import app.alice.identity.Signups;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class AccountService implements Accounts, AccountAccess {

    /** An account and what the user may do with it now. */
    record Status(Account account, Optional<Lock> lock, Optional<LocalDate> deletionOn, LocalDate today) {
    }

    private final AccountRepository accounts;
    private final Consents consents;
    private final Signups signups;
    private final AccountValues values;
    private final Release release;
    private final Analytics analytics;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    AccountService(AccountRepository accounts, Consents consents, Signups signups, AccountValues values, Release release,
            Analytics analytics, ApplicationEventPublisher events, Clock clock) {
        this.accounts = accounts;
        this.consents = consents;
        this.signups = signups;
        this.values = values;
        this.release = release;
        this.analytics = analytics;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public Account get(UUID userId) {
        return find(userId).account();
    }

    @Override
    public LocalDate today(UUID userId) {
        return today(get(userId).timeZone());
    }

    Status status(UUID userId) {
        AccountRepository.Row row = find(userId);
        ZoneId timeZone = row.account().timeZone();
        List<Consents.Withdrawal> withdrawals = consents.withdrawals(userId);
        Optional<LocalDate> deletionOn = Stream.concat(
                Stream.ofNullable(row.deletionRequestedAt())
                        .map(at -> deletionDay(at, values.deletion().daysAfterRequest(), timeZone)),
                withdrawals.stream()
                        .map(withdrawal -> deletionDay(withdrawal.at(), values.deletion().daysAfterWithdrawal(), timeZone)))
                .min(Comparator.naturalOrder());
        return new Status(row.account(), lock(row.deletionRequestedAt() != null, withdrawals), deletionOn, today(timeZone));
    }

    @Override
    public Optional<Lock> lock(UUID userId) {
        return lock(accounts.deletionRequestedAt(userId).isPresent(), consents.withdrawals(userId));
    }

    private static Optional<Lock> lock(boolean deletionRequested, List<Consents.Withdrawal> withdrawals) {
        if (deletionRequested) {
            return Optional.of(Lock.DELETION);
        }
        return withdrawals.stream()
                .map(withdrawal -> withdrawal.type() == Consents.Type.SERVICE ? Lock.SERVICE : Lock.HEALTH_DATA)
                .min(Comparator.naturalOrder());
    }

    /** Refuses with {@code under_18}. Call before anything about the person is stored. */
    void checkAge(int birthYear, @Nullable Boolean turned18, ZoneId timeZone) {
        int currentYear = today(timeZone).getYear();
        if (birthYear < currentYear - values.oldestAge() || birthYear > currentYear) {
            throw ApiException.invalid("invalid_birth_year", "Not a possible birth year");
        }
        if (!AgeCheck.isOldEnough(values.minimumAge(), currentYear, birthYear, turned18)) {
            throw ApiException.invalid("under_18", "Alice is for people aged 18 and over");
        }
    }

    @Transactional
    public void create(UUID userId, int birthYear, ZoneId timeZone) {
        if (accounts.create(userId, clock.instant(), birthYear, timeZone)) {
            analytics.track(userId, "onboarding_started", Map.of());
        }
    }

    @Transactional
    public void changeTimeZone(UUID userId, ZoneId timeZone) {
        accounts.updateTimeZone(userId, timeZone);
    }

    /**
     * Updates "About you". What the user leaves out keeps its value, and answers that are replaced are kept for a while.
     * Height and weight are only used to work out the BMI, and anything this release doesn't ask for isn't kept.
     *
     * <p>Reads committed data, so that after waiting for a change in another tab it sees what that one did.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void changeProfile(UUID userId, @Nullable Sex sex, int daysPerWeek, int minutesPerDay,
            @Nullable Boolean willingToFollowPlan, @Nullable BigDecimal heightCm, @Nullable BigDecimal weightKg) {
        if (!values.daysPerWeek().allows(daysPerWeek) || !values.minutesPerDay().allows(minutesPerDay)) {
            throw ApiException.invalid("invalid_time_commitment", "Not one of the days or minutes on offer");
        }
        boolean asked = asksForCalmProgramme();
        accounts.lock(userId);
        Profile before = get(userId).profile();
        accounts.updateProfile(userId, clock.instant(), sex, daysPerWeek, minutesPerDay,
                asked ? willingToFollowPlan : null, asked ? bmi(heightCm, weightKg) : null);
        // The first answer isn't a change.
        if (before.hasTimeCommitment()
                && (before.daysPerWeek() != daysPerWeek || before.minutesPerDay() != minutesPerDay)) {
            analytics.track(userId, "time_commitment_changed",
                    Map.of("days_per_week", daysPerWeek, "minutes_per_day", minutesPerDay));
            events.publishEvent(new TimeCommitmentChanged(userId));
        }
    }

    private @Nullable BigDecimal bmi(@Nullable BigDecimal heightCm, @Nullable BigDecimal weightKg) {
        if (heightCm == null && weightKg == null) {
            return null;
        }
        if (heightCm == null || weightKg == null || !values.heightCm().contains(heightCm)
                || !values.weightKg().contains(weightKg)) {
            throw ApiException.invalid("invalid_body_measurements", "Height or weight is missing or out of range");
        }
        return Bmi.of(heightCm, weightKg);
    }

    /** M14, height and weight are asked only when the Calm Programme is offered (D-43). */
    boolean asksForCalmProgramme() {
        return release.offered().calmProgramme();
    }

    @Override
    @Transactional
    public LocalDate requestDeletion(UUID userId) {
        accounts.requestDeletion(userId, clock.instant());
        // Not always the end of this wait: a consent withdrawn earlier may already have set an earlier day.
        return status(userId).deletionOn().orElseThrow();
    }

    @Override
    @Transactional
    public List<UUID> dueForDeletion() {
        Instant now = clock.instant();
        Instant requestedUntil = now.minus(Duration.ofDays(values.deletion().daysAfterRequest()));
        Instant withdrawnUntil = now.minus(Duration.ofDays(values.deletion().daysAfterWithdrawal()));
        // The withdrawal is in identity's records, which may be deleted before the rest. So note it here first.
        consents.withdrawnUntil(withdrawnUntil).forEach(userId -> accounts.requestDeletion(userId, requestedUntil));
        // Sign-ups that broke off between the two databases. Nobody can sign in to these accounts.
        Instant startedUntil = now.minus(Duration.ofDays(values.deletion().daysAfterUnfinishedSignup()));
        signups.neverFinished(accounts.neverUsedSince(startedUntil))
                .forEach(userId -> accounts.requestDeletion(userId, requestedUntil));
        return accounts.deletionRequestedUntil(requestedUntil);
    }

    private AccountRepository.Row find(UUID userId) {
        return accounts.find(userId).orElseThrow(() -> ApiException.notFound("Account"));
    }

    private LocalDate today(ZoneId timeZone) {
        return LocalDate.ofInstant(clock.instant(), timeZone);
    }

    private static LocalDate deletionDay(Instant from, int days, ZoneId timeZone) {
        return LocalDate.ofInstant(from, timeZone).plusDays(days);
    }
}
