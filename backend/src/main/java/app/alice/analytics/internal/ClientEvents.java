package app.alice.analytics.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import app.alice.common.ApiException;
import app.alice.config.ConfigFiles;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Events that only the app can see. */
@Service
class ClientEvents {

    private final AnalyticsEvents events;
    private final Clock clock;
    private final EventList list;
    private final AnalyticsFile.Client client;

    ClientEvents(AnalyticsEvents events, ConfigFiles configFiles, Clock clock) {
        AnalyticsFile file = configFiles.load("analytics.yaml", AnalyticsFile.class);
        this.events = events;
        this.clock = clock;
        this.list = new EventList(file.events());
        this.client = file.client();
    }

    /** All or nothing. Safe to repeat: each event has an ID made by the client. */
    @Transactional
    public void accept(UUID userId, List<ClientEvent> sent) {
        Instant now = clock.instant();
        // Always in the same order: two requests with the same events must not wait for each other.
        for (ClientEvent event : sent.stream().sorted(Comparator.comparing(ClientEvent::id)).toList()) {
            events.store(userId, event.id(), check(event, now), event.occurredAt(), now);
        }
    }

    private EventList.Checked check(ClientEvent event, Instant now) {
        if (event.occurredAt().isAfter(now.plus(Duration.ofMinutes(client.clockToleranceMinutes())))
                || event.occurredAt().isBefore(now.minus(Duration.ofDays(client.acceptedForDays())))) {
            throw ApiException.invalid("invalid_event", "An event is too old or in the future");
        }
        try {
            return list.fromClient(event.name(), event.properties());
        } catch (IllegalArgumentException e) {
            throw ApiException.invalid("invalid_event", e.getMessage());
        }
    }

    record ClientEvent(UUID id, String name, Instant occurredAt, Map<String, Object> properties) {
    }
}
