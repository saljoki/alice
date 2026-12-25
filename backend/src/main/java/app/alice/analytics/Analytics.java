package app.alice.analytics;

import java.util.Map;
import java.util.UUID;

public interface Analytics {

    /**
     * Records an event from the list in {@code config/analytics.yaml}, inside the caller's transaction.
     *
     * @param properties only those the list allows, as whole numbers, strings or enum values. Never an answer or anything
     *                   a user wrote
     * @throws IllegalArgumentException in tests, if the list doesn't allow the event as given. That is a programming
     *                                  error, so in production the event is dropped and logged instead
     */
    void track(UUID userId, String event, Map<String, ?> properties);
}
