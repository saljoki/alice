package app.alice.identity.internal;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import app.alice.common.CurrentUser;
import app.alice.identity.Consents.Type;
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

    ConsentController(ConsentLedger ledger) {
        this.ledger = ledger;
    }

    @GetMapping
    ConsentList current(@CurrentUser UUID userId) {
        return new ConsentList(ledger.latest(userId).stream()
                .map(entry -> new Consent(entry.type(), entry.given(), entry.wordingVersion(), entry.decidedAt())).toList());
    }

    @PostMapping
    ConsentList decide(@CurrentUser UUID userId, @Valid @RequestBody Decision decision) {
        ledger.decide(userId, decision.type(), decision.given(), decision.wordingVersion());
        return current(userId);
    }
}
