package app.alice.analytics.internal;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/** {@code config/analytics.yaml}: the only events and properties that can be stored. */
record AnalyticsFile(String status, Client client, Reports reports, Map<String, Event> events) {

    AnalyticsFile {
        events = Map.copyOf(events);
        events.forEach((name, event) -> {
            require(name.matches("[a-z][a-z_]{0,39}"), name + " is not a usable event name");
            if (event.clientMaySend()) {
                event.properties().forEach((property, rule) -> require(rule.type() != Type.CODE || rule.pattern() != null,
                        name + "." + property + " comes from a client, so its codes need a pattern"));
            }
        });
    }

    record Client(int acceptedForDays, int clockToleranceMinutes) {
        Client {
            require(acceptedForDays > 0 && clockToleranceMinutes >= 0, "client has a period that can't be right");
        }
    }

    record Reports(int minimumGroupSize, List<String> onboardingSteps) {

        private static final int SMALLEST_SAFE_GROUP = 10;

        Reports {
            require(minimumGroupSize >= SMALLEST_SAFE_GROUP, "minimumGroupSize must be at least " + SMALLEST_SAFE_GROUP);
            onboardingSteps = List.copyOf(onboardingSteps);
            require(onboardingSteps.stream().distinct().count() == onboardingSteps.size(), "an onboarding step is listed twice");
        }
    }

    record Event(boolean revealsHealth, boolean clientMaySend, Map<String, Property> properties) {
        Event {
            properties = Map.copyOf(properties);
        }
    }

    enum Type {
        INTEGER, CHOICE, CODE
    }

    record Property(Type type, @Nullable Long min, @Nullable Long max, @Nullable List<String> values,
            @Nullable String pattern, @Nullable Boolean optional) {

        /** For a code without a pattern of its own. Long enough for a release ID, too short and too plain for a sentence. */
        private static final Pattern ANY_CODE = Pattern.compile("[A-Za-z0-9_.+-]{1,64}");

        Property {
            require(type != null, "a property has no type");
            require((min != null) == (type == Type.INTEGER), "an integer needs a minimum, and nothing else has one");
            require(max == null || type == Type.INTEGER && max >= min, "a maximum only fits an integer, above its minimum");
            require((values != null && !values.isEmpty()) == (type == Type.CHOICE), "a choice needs values, and nothing else has them");
            require(pattern == null || type == Type.CODE, "only a code has a pattern");
        }

        boolean isRequired() {
            return !Boolean.TRUE.equals(optional);
        }

        /** Whether one value, already a {@code Long} or a {@code String}, may be stored. */
        boolean allows(Object value) {
            return switch (type) {
                case INTEGER -> value instanceof Long number && number >= min && (max == null || number <= max);
                case CHOICE -> value instanceof String text && values.contains(text);
                case CODE -> value instanceof String text
                        && (pattern == null ? ANY_CODE.matcher(text).matches() : text.matches(pattern));
            };
        }
    }

    private static void require(boolean holds, String problem) {
        if (!holds) {
            throw new IllegalArgumentException("analytics.yaml: " + problem);
        }
    }
}
