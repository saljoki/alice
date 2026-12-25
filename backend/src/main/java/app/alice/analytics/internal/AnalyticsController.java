package app.alice.analytics.internal;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import app.alice.common.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AnalyticsController {

    private final ClientEvents events;

    AnalyticsController(ClientEvents events) {
        this.events = events;
    }

    @PostMapping("/api/events")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void record(@CurrentUser UUID userId, @Valid @RequestBody Batch batch) {
        events.accept(userId, batch.events().stream()
                .map(event -> new ClientEvents.ClientEvent(event.id(), event.name(), event.occurredAt(),
                        event.properties() == null ? Map.of() : event.properties()))
                .toList());
    }

    record Batch(@NotNull @Size(min = 1, max = 50) List<@NotNull @Valid Event> events) {
    }

    record Event(@NotNull UUID id, @NotNull String name, @NotNull Instant occurredAt,
            @Nullable Map<String, Object> properties) {
    }
}
