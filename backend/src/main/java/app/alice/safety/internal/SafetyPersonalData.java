package app.alice.safety.internal;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import app.alice.common.PersonalData;
import app.alice.safety.Trigger;
import com.fasterxml.jackson.annotation.JsonRawValue;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
class SafetyPersonalData implements PersonalData {

    private final SafetyEvents events;
    private final SafetyValues values;

    SafetyPersonalData(SafetyEvents events, SafetyValues values) {
        this.events = events;
        this.values = values;
    }

    @Override
    public Set<String> tables() {
        return Set.of("safety_event");
    }

    @Override
    public String section() {
        return "safety_events";
    }

    @Override
    public Object export(UUID userId) {
        return events.all(userId).stream()
                .map(event -> new Exported(event.trigger(), values.file().explanations().get(event.trigger()),
                        event.occurredAt(), event.recordedAt(), event.shown(), event.openedFrom(), event.inputs(),
                        event.releaseId()))
                .toList();
    }

    @Override
    public void delete(UUID userId) {
        events.deleteAll(userId);
    }

    /** @param basedOn the numbers the rule looked at, already JSON */
    record Exported(Trigger trigger, String explanation, Instant occurredAt, Instant recordedAt, String shown,
            @Nullable String openedFrom, @JsonRawValue @Nullable String basedOn, String releaseId) {
    }
}
