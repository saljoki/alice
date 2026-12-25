package app.alice.identity.internal;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import app.alice.common.ApiException;
import app.alice.common.CurrentUser;
import app.alice.identity.AccountAccess;
import app.alice.identity.Consents.Type;
import app.alice.identity.UserNotices;
import app.alice.identity.UserNotices.Notice;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/consents")
class ConsentController {

    record Consent(Type type, boolean given, String wordingVersion, Instant decidedAt) {
    }

    record ConsentList(List<Consent> consents) {
    }

    record Decision(@NotNull Type type, @NotNull Boolean given, @NotNull String wordingVersion) {
    }

    private final ConsentLedger ledger;
    private final AccountAccess access;
    private final UserNotices notices;

    ConsentController(ConsentLedger ledger, AccountAccess access, UserNotices notices) {
        this.ledger = ledger;
        this.access = access;
        this.notices = notices;
    }

    @GetMapping
    ConsentList current(@CurrentUser UUID userId) {
        return new ConsentList(ledger.latest(userId).stream()
                .map(entry -> new Consent(entry.type(), entry.given(), entry.wordingVersion(), entry.decidedAt())).toList());
    }

    /**
     * Withdrawing must stay as easy as agreeing, so it needs no new sign-in. But it ends in a deletion, and whoever finds
     * an open browser can do it. So the person hears about it by email and can still change it back.
     */
    @PostMapping
    ConsentList decide(@CurrentUser UUID userId, @Valid @RequestBody Decision decision) {
        boolean wasOpen = access.lock(userId).isEmpty();
        ledger.decide(userId, decision.type(), decision.given(), decision.wordingVersion());
        if (wasOpen && access.lock(userId).isPresent()) {
            tell(userId);
        }
        return current(userId);
    }

    private void tell(UUID userId) {
        try {
            notices.send(userId, Notice.CONSENT_WITHDRAWN);
        } catch (ApiException e) {
            // Already logged. The withdrawal counts, whether or not the email could be sent.
        }
    }
}
