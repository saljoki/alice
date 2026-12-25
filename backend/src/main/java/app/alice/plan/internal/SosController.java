package app.alice.plan.internal;

import java.time.Instant;
import java.util.UUID;

import app.alice.common.CurrentUser;
import app.alice.plan.internal.SosService.SosView;
import app.alice.plan.internal.SosService.Use;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sos")
class SosController {

    private final SosService sos;

    SosController(SosService sos) {
        this.sos = sos;
    }

    record UseRequest(@NotNull UUID id, @NotNull String exerciseId, @NotNull @Min(0) @Max(86_400) Integer durationSeconds,
            @Nullable @Min(0) @Max(10) Integer before, @Nullable @Min(0) @Max(10) Integer after, @NotNull Instant usedAt,
            @NotNull @Pattern(regexp = "[a-z_]{1,40}") String entryScreen) {
    }

    @GetMapping
    SosView exercises(@CurrentUser UUID userId) {
        return sos.exercises(userId);
    }

    @PostMapping("/uses")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void log(@CurrentUser UUID userId, @Valid @RequestBody UseRequest request) {
        sos.log(userId, new Use(request.id(), request.exerciseId(), request.durationSeconds(), request.before(), request.after(),
                request.usedAt(), request.entryScreen()));
    }
}
