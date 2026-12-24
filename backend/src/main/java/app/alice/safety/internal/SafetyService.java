package app.alice.safety.internal;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import app.alice.safety.RecentStress;
import app.alice.safety.Safety;
import app.alice.safety.SafetyNotice;
import app.alice.safety.SafetyNotice.Display;
import app.alice.safety.Trigger;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** S1 to S3. The user asks for S4 themselves: see {@link HelpService}. */
@Service
class SafetyService implements Safety {

    private final SafetyEvents events;
    private final SafetyRules rules;
    private final String releaseId;
    private final Clock clock;

    SafetyService(SafetyEvents events, SafetyValues values, Clock clock) {
        this.events = events;
        this.rules = values.rules();
        this.releaseId = values.releaseId();
        this.clock = clock;
    }

    @Override
    @Transactional
    public SafetyNotice safetyQuestionAnsweredYes(UUID userId) {
        Instant now = clock.instant();
        record(userId, Trigger.S1, dayOf(now), now, null);
        return new SafetyNotice(Trigger.S1, Display.SCREEN);
    }

    @Override
    @Transactional
    public Optional<SafetyNotice> afterCheckin(UUID userId, Instant recordedAt, RecentStress recentStress) {
        List<Integer> stress = recentStress.newestFirst(userId, rules.s2().outOfLatest());
        if (!rules.sustainedHighStress(stress)) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        String cause = recordedAt.toString();
        SafetyEvents.Event last = events.latest(userId, Trigger.S2).orElse(null);
        if (last != null && last.sourceKey().equals(cause)) {
            // The same request again: the first answer may never have arrived.
            return Optional.of(new SafetyNotice(Trigger.S2, Display.SCREEN));
        }
        Display display = rules.displayOfSustainedStress(last == null ? null : last.occurredAt(), now);
        if (display == Display.SCREEN) {
            record(userId, Trigger.S2, cause, now, json("daily_stress", stress));
        }
        return Optional.of(new SafetyNotice(Trigger.S2, display));
    }

    @Override
    @Transactional
    public Optional<SafetyNotice> afterTraitAnxiety(UUID userId, int score) {
        return rules.highTraitAnxiety(score)
                ? Optional.of(highScore(userId, "sticsa_trait", List.of(score)))
                : Optional.empty();
    }

    @Override
    @Transactional
    public Optional<SafetyNotice> afterPerceivedStress(UUID userId, List<Integer> latestScoresNewestFirst) {
        return rules.repeatedHighPerceivedStress(latestScoresNewestFirst)
                ? Optional.of(highScore(userId, "pss10", rules.latestPerceivedStress(latestScoresNewestFirst)))
                : Optional.empty();
    }

    private SafetyNotice highScore(UUID userId, String questionnaire, List<Integer> scores) {
        Instant now = clock.instant();
        record(userId, Trigger.S3, questionnaire + ":" + dayOf(now), now, json(questionnaire, scores));
        return new SafetyNotice(Trigger.S3, Display.SCREEN);
    }

    private void record(UUID userId, Trigger trigger, String cause, Instant now, @Nullable String inputs) {
        events.record(userId, new SafetyEvents.Event(trigger, cause, now, now, releaseId, SafetyEvents.SCREEN, null, inputs));
    }

    /** S1 and S3 can't truly happen twice in a day: the same questionnaire is weeks apart. */
    private static String dayOf(Instant now) {
        return LocalDate.ofInstant(now, ZoneOffset.UTC).toString();
    }

    private static String json(String name, List<Integer> numbers) {
        return "{\"" + name + "\": " + numbers + "}";
    }}
