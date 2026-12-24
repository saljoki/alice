package app.alice.safety.internal;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.alice.safety.Trigger;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/**
 * {@code config/safety.yaml}. The bounds are in code on purpose: a config change can fine-tune a trigger, but can't set
 * it so high that it never fires. There is no field that turns anything off, and an unknown field stops the start-up.
 */
record SafetyFile(String status, String message, List<Resource> resources, int cacheMinutes, Triggers triggers,
        Map<Trigger, String> explanations) {

    private static final String EMERGENCY_NUMBER = "999";

    SafetyFile {
        requireText(message, "message");
        resources = List.copyOf(resources);
        Set<String> ids = new HashSet<>();
        for (Resource resource : resources) {
            require(ids.add(resource.id()), "resource " + resource.id() + " is listed twice");
        }
        require(resources.stream().map(Resource::action)
                        .anyMatch(action -> action.type() == ActionType.CALL && action.value().equals(EMERGENCY_NUMBER)),
                "the resources must include a call to " + EMERGENCY_NUMBER);
        requireBetween(cacheMinutes, 1, 60, "cacheMinutes");
        explanations = Map.copyOf(explanations);
        for (Trigger trigger : Trigger.values()) {
            requireText(explanations.get(trigger), "explanation of " + trigger);
        }
    }

    record Triggers(S2 s2, S3 s3) {
    }

    record S2(int stressAtLeast, int checkinsNeeded, int outOfLatest, int fullScreenAgainAfterDays) {
        S2 {
            requireBetween(stressAtLeast, 6, 10, "s2.stressAtLeast");
            requireBetween(outOfLatest, 3, 14, "s2.outOfLatest");
            requireBetween(checkinsNeeded, 2, Math.min(7, outOfLatest), "s2.checkinsNeeded");
            requireBetween(fullScreenAgainAfterDays, 1, 14, "s2.fullScreenAgainAfterDays");
        }
    }

    /** STICSA-Trait runs from 21 to 84 and PSS-10 from 0 to 40. */
    record S3(int traitAnxietyAtLeast, int perceivedStressAtLeast, int perceivedStressInARow, int cardForDays) {
        S3 {
            requireBetween(traitAnxietyAtLeast, 30, 55, "s3.traitAnxietyAtLeast");
            requireBetween(perceivedStressAtLeast, 20, 32, "s3.perceivedStressAtLeast");
            requireBetween(perceivedStressInARow, 1, 2, "s3.perceivedStressInARow");
            requireBetween(cardForDays, 7, 56, "s3.cardForDays");
        }
    }

    record Resource(String id, String name, String description, String hours, Action action) {
        Resource {
            requireText(id, "resource id");
            requireText(name, "name of " + id);
            requireText(description, "description of " + id);
            requireText(hours, "hours of " + id);
            require(action != null, id + " has no action");
        }
    }

    record Action(ActionType type, String value, String label,
            @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable String prefill) {
        Action {
            requireText(label, "label of an action");
            require(value != null && value.matches(type == ActionType.WEB ? "https://\\S+" : "[0-9]{3,15}"),
                    "a wrong number or address: " + value);
            require(prefill == null || type == ActionType.TEXT, "only a text message can have a prefill");
        }
    }

    enum ActionType {
        CALL, TEXT, WEB
    }

    private static void requireBetween(int value, int min, int max, String name) {
        require(value >= min && value <= max, "%s is %d but must be from %d to %d".formatted(name, value, min, max));
    }

    private static void requireText(@Nullable String text, String name) {
        require(text != null && !text.isBlank(), name + " is missing");
    }

    private static void require(boolean holds, String problem) {
        if (!holds) {
            throw new IllegalArgumentException("safety.yaml: " + problem);
        }
    }
}
