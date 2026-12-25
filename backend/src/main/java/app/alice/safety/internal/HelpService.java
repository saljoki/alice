package app.alice.safety.internal;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import app.alice.safety.RecentStress;
import app.alice.safety.Trigger;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The help control (S4) and the help card on Home. */
@Service
class HelpService {

    private final SafetyEvents events;
    private final RecentStress recentStress;
    private final SafetyRules rules;
    private final String releaseId;
    private final Clock clock;

    HelpService(SafetyEvents events, RecentStress recentStress, SafetyValues values, Clock clock) {
        this.events = events;
        this.recentStress = recentStress;
        this.rules = values.rules();
        this.releaseId = values.releaseId();
        this.clock = clock;
    }

    /**
     * The record must not be lost because a device's clock is wrong, so a time that can't be right counts as now.
     *
     * @param id made by the client, so that a repeated request is recorded once
     */
    @Transactional
    public void opened(UUID userId, UUID id, Instant openedAt, String screen) {
        Instant now = clock.instant();
        Instant occurredAt = openedAt.isAfter(now) || openedAt.isBefore(Instant.EPOCH) ? now : openedAt;
        events.record(userId, new SafetyEvents.Event(Trigger.S4, id.toString(), occurredAt, now, releaseId,
                SafetyEvents.SCREEN, screen, null));
    }

    /** While S2 holds, and for a while after S3. */
    @Transactional(readOnly = true)
    public boolean showsCard(UUID userId) {
        return rules.sustainedHighStress(recentStress.newestFirst(userId, rules.s2().outOfLatest()))
                || rules.cardAfterHighScore(
                        events.latest(userId, Trigger.S3).map(SafetyEvents.Event::occurredAt).orElse(null), clock.instant());
    }
}
