package app.alice.account.internal;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import app.alice.account.Profile;
import app.alice.common.PersonalData;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
class AccountPersonalData implements PersonalData {

    record Export(Instant createdAt, String timeZone, int birthYear, Profile.@Nullable Sex sex,
            @Nullable Integer daysPerWeek, @Nullable Integer minutesPerDay, @Nullable Boolean willingToFollowPlan,
            @Nullable BigDecimal bodyMassIndex, @Nullable Instant deletionRequestedAt,
            List<AccountRepository.ReplacedAnswers> replacedAnswers) {
    }

    private final AccountRepository accounts;

    AccountPersonalData(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public Set<String> tables() {
        return Set.of("account", "profile_change");
    }

    @Override
    public String section() {
        return "account";
    }

    @Override
    public @Nullable Object export(UUID userId) {
        return accounts.find(userId).map(row -> {
            Profile profile = row.account().profile();
            return new Export(row.account().createdAt(), row.account().timeZone().getId(), profile.birthYear(),
                    profile.sex(), profile.daysPerWeek(), profile.minutesPerDay(), profile.willingToFollowPlan(),
                    profile.bmi(), row.deletionRequestedAt(), accounts.replacedAnswers(userId));
        }).orElse(null);
    }

    @Override
    public void delete(UUID userId) {
        accounts.delete(userId);
    }
}
