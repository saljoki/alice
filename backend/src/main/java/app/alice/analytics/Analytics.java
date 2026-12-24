package app.alice.analytics;

import java.util.Map;
import java.util.UUID;

public interface Analytics {

    /**
     * Records an event from the list in {@code config/analytics.yaml}, inside the caller's transaction.
     *
     * @param properties only those the list allows. Never a score, an answer or anything a user wrote
     */
    void track(UUID userId, String event, Map<String, ?> properties);
}
