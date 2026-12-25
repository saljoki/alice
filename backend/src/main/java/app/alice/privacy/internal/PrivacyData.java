package app.alice.privacy.internal;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import app.alice.common.PersonalData;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** What this module itself holds about a user. */
@Component
class PrivacyData implements PersonalData {

    private final InactiveAccounts inactiveAccounts;

    PrivacyData(InactiveAccounts inactiveAccounts) {
        this.inactiveAccounts = inactiveAccounts;
    }

    @Override
    public Set<String> tables() {
        return Set.of("account_deletion", "inactivity_notice");
    }

    @Override
    public String section() {
        return "account_removal";
    }

    @Override
    public Export export(UUID userId) {
        return new Export(inactiveAccounts.noticeSent(userId).orElse(null));
    }

    /** The row in account_deletion stays: it is the deletion marker. */
    @Override
    public void delete(UUID userId) {
        inactiveAccounts.dropNotice(userId);
    }

    record Export(@Nullable Instant inactivityNoticeSentAt) {
    }
}
