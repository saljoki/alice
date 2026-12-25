package app.alice.account.internal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import app.alice.account.Profile;
import app.alice.common.ApiException;
import app.alice.common.CurrentUser;
import app.alice.identity.AccountAccess.Lock;
import app.alice.identity.Consents;
import app.alice.identity.Consents.Type;
import app.alice.identity.Signups;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class AccountController {

    enum Access {
        ACTIVE, LOCKED
    }

    /**
     * The user's own view. The BMI is never shown, only whether there is one.
     *
     * @param accountId lets a browser keep what it couldn't send for the same person only
     */
    record Me(UUID accountId, Access access, @Nullable Lock lockedBecause, @Nullable LocalDate deletionOn, MyProfile profile,
            Asks asks, String timeZone, LocalDate today) {
    }

    record MyProfile(Profile.@Nullable Sex sex, @Nullable Integer daysPerWeek, @Nullable Integer minutesPerDay,
            @Nullable Boolean willingToFollowPlan, boolean hasBmi) {
    }

    record Asks(boolean willingToFollowPlan, boolean bodyMeasurements) {
    }

    record ConsentChoice(@NotNull Type type, @NotNull Boolean given, @NotNull String wordingVersion) {
    }

    record NewAccount(@NotNull String signupToken, @NotNull Integer birthYear, @Nullable Boolean turned18,
            @NotNull String timeZone, @NotNull List<@NotNull @Valid ConsentChoice> consents) {
    }

    /** Height and weight must not reach a log, so this doesn't print them. */
    record ProfileChange(Profile.@Nullable Sex sex, @NotNull Integer daysPerWeek, @NotNull Integer minutesPerDay,
            @Nullable Boolean willingToFollowPlan, @Nullable BigDecimal heightCm, @Nullable BigDecimal weightKg) {

        @Override
        public String toString() {
            return "ProfileChange[hidden]";
        }
    }

    record TimeZoneChange(@NotNull String timeZone) {
    }

    private final AccountService accounts;
    private final Signups signups;

    AccountController(AccountService accounts, Signups signups) {
        this.accounts = accounts;
        this.signups = signups;
    }

    /** Everything is checked before anything is stored, and the whole request can be sent again (see {@link Signups}). */
    @PostMapping("/account")
    ResponseEntity<Me> create(@Valid @RequestBody NewAccount request) {
        ZoneId timeZone = timeZone(request.timeZone());
        accounts.checkAge(request.birthYear(), request.turned18(), timeZone);
        List<Consents.Choice> consents = request.consents().stream()
                .map(choice -> new Consents.Choice(choice.type(), choice.given(), choice.wordingVersion())).toList();
        UUID userId = signups.reservedUserId(request.signupToken(), consents);
        accounts.create(userId, request.birthYear(), timeZone);
        String cookie = signups.complete(request.signupToken(), consents);
        return ResponseEntity.status(HttpStatus.CREATED).header(HttpHeaders.SET_COOKIE, cookie).body(me(userId));
    }

    @GetMapping("/me")
    Me me(@CurrentUser UUID userId) {
        AccountService.Status status = accounts.status(userId);
        Profile profile = status.account().profile();
        boolean calm = accounts.asksForCalmProgramme();
        return new Me(userId, status.lock().isPresent() ? Access.LOCKED : Access.ACTIVE, status.lock().orElse(null),
                status.deletionOn().orElse(null),
                new MyProfile(profile.sex(), profile.daysPerWeek(), profile.minutesPerDay(),
                        profile.willingToFollowPlan(), profile.bmi() != null),
                new Asks(calm, calm), status.account().timeZone().getId(), status.today());
    }

    @PutMapping("/profile")
    Me changeProfile(@CurrentUser UUID userId, @Valid @RequestBody ProfileChange change) {
        accounts.changeProfile(userId, change.sex(), change.daysPerWeek(), change.minutesPerDay(),
                change.willingToFollowPlan(), change.heightCm(), change.weightKg());
        return me(userId);
    }

    @PutMapping("/account/time-zone")
    Me changeTimeZone(@CurrentUser UUID userId, @Valid @RequestBody TimeZoneChange change) {
        accounts.changeTimeZone(userId, timeZone(change.timeZone()));
        return me(userId);
    }

    /** Only named regions: a fixed offset such as {@code +01:00} would be wrong after the clocks change. */
    private static ZoneId timeZone(String id) {
        if (!ZoneId.getAvailableZoneIds().contains(id)) {
            throw ApiException.invalid("invalid_time_zone", "Not a known time zone");
        }
        return ZoneId.of(id);
    }
}
