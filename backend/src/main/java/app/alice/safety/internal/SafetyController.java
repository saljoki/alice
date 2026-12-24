package app.alice.safety.internal;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import app.alice.common.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/safety")
class SafetyController {

    private final HelpService help;
    private final SafetyValues values;

    SafetyController(HelpService help, SafetyValues values) {
        this.help = help;
        this.values = values;
    }

    /** Public and the same for everyone, so any cache may keep it. */
    @GetMapping("/resources")
    ResponseEntity<Resources> resources() {
        SafetyFile file = values.file();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(file.cacheMinutes())).cachePublic())
                .eTag(values.releaseId())
                .body(new Resources(values.releaseId(), file.message(), file.resources()));
    }

    @PostMapping("/help-opened")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void helpOpened(@CurrentUser UUID userId, @Valid @RequestBody HelpOpened request) {
        help.opened(userId, request.id(), request.openedAt(), request.screen());
    }

    @GetMapping("/card")
    Card card(@CurrentUser UUID userId) {
        return new Card(help.showsCard(userId));
    }

    record Resources(String version, String message, List<SafetyFile.Resource> resources) {
    }

    /** @param screen a screen name or path, never text */
    record HelpOpened(@NotNull UUID id, @NotNull Instant openedAt,
            @NotNull @Pattern(regexp = "[A-Za-z0-9_/:-]{1,64}") String screen) {
    }

    record Card(boolean show) {
    }
}
