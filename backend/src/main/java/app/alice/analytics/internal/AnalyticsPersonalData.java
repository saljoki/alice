package app.alice.analytics.internal;

import java.util.Set;
import java.util.UUID;

import app.alice.common.PersonalData;
import org.springframework.stereotype.Component;

@Component
class AnalyticsPersonalData implements PersonalData {

    private final AnalyticsEvents events;

    AnalyticsPersonalData(AnalyticsEvents events) {
        this.events = events;
    }

    @Override
    public Set<String> tables() {
        return Set.of("analytics_event");
    }

    @Override
    public String section() {
        return "usage_events";
    }

    @Override
    public Object export(UUID userId) {
        return events.all(userId);
    }

    @Override
    public void delete(UUID userId) {
        events.deleteAll(userId);
    }
}
