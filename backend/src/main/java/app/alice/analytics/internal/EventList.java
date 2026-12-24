package app.alice.analytics.internal;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Checks an event against the list. What it lets through can't contain text that a user wrote. */
record EventList(Map<String, AnalyticsFile.Event> events) {

    /** @param properties as they may be stored */
    record Checked(String name, boolean revealsHealth, Map<String, Object> properties) {
    }

    /** An event from our own code. */
    Checked fromBackend(String name, Map<String, ?> properties) {
        return check(name, find(name), properties);
    }

    /** An event from the app, which may only send those that the backend can't see for itself. */
    Checked fromClient(String name, Map<String, ?> properties) {
        AnalyticsFile.Event event = find(name);
        if (!event.clientMaySend()) {
            throw new IllegalArgumentException("Not an event that a client may send");
        }
        return check(name, event, properties);
    }

    private AnalyticsFile.Event find(String name) {
        AnalyticsFile.Event event = events.get(name);
        if (event == null) {
            throw new IllegalArgumentException("Not in the event list");
        }
        return event;
    }

    /** The messages never repeat a value: it could be anything. */
    private static Checked check(String name, AnalyticsFile.Event event, Map<String, ?> given) {
        if (!event.properties().keySet().containsAll(given.keySet())) {
            throw new IllegalArgumentException(name + " has a property that is not in the event list");
        }
        Map<String, Object> checked = new TreeMap<>();
        event.properties().forEach((property, rule) -> {
            Object value = given.get(property);
            if (value != null && !value.equals("")) {
                checked.put(property, check(name + "." + property, rule, value));
            } else if (rule.isRequired()) {
                throw new IllegalArgumentException(name + " needs " + property);
            }
        });
        return new Checked(name, event.revealsHealth(), checked);
    }

    private static Object check(String property, AnalyticsFile.Property rule, Object value) {
        Object plain = switch (value) {
            case Integer number -> number.longValue();
            case Enum<?> constant -> constant.name().toLowerCase(Locale.ROOT);
            default -> value;
        };
        if (!rule.allows(plain)) {
            throw new IllegalArgumentException(property + " has a value that the event list doesn't allow");
        }
        return plain;
    }
}
