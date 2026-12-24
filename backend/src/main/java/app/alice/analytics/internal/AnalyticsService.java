package app.alice.analytics.internal;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import app.alice.analytics.Analytics;
import app.alice.config.ConfigFiles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AnalyticsService implements Analytics {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);

    private final AnalyticsEvents events;
    private final Clock clock;
    private final EventList list;
    private final boolean strict;

    AnalyticsService(AnalyticsEvents events, ConfigFiles configFiles, Clock clock,
            @Value("${alice.analytics.strict:false}") boolean strict) {
        this.events = events;
        this.clock = clock;
        this.strict = strict;
        this.list = new EventList(configFiles.load("analytics.yaml", AnalyticsFile.class).events());
    }

    @Override
    @Transactional
    public void track(UUID userId, String event, Map<String, ?> properties) {
        EventList.Checked checked;
        try {
            checked = list.fromBackend(event, properties);
        } catch (IllegalArgumentException e) {
            // A mistake in our own code. Tests must fail on it, but it must not cost a user their check-in or their plan.
            if (strict) {
                throw e;
            }
            log.error("Usage event dropped: {}", e.getMessage());
            return;
        }
        Instant now = clock.instant();
        events.store(userId, UUID.randomUUID(), checked, now, now);
    }
}
