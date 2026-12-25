package app.alice.programme.internal;

import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

import app.alice.allocation.Allocation.LifeArea;
import app.alice.allocation.Allocation.Pace;
import app.alice.common.ApiException;
import app.alice.common.CurrentUser;
import app.alice.programme.internal.Programme.Kind;
import app.alice.programme.internal.ProgrammeView.Programmes;
import app.alice.programme.internal.ProgrammeView.SessionContent;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/programmes")
class ProgrammeController {

    private final ProgrammeService programmes;

    ProgrammeController(ProgrammeService programmes) {
        this.programmes = programmes;
    }

    record Changed(Programmes programmes) {
    }

    record CompleteRequest(@NotNull UUID completionId, @NotNull @Min(0) @Max(86_400) Integer durationSeconds,
            @Nullable String activityId, @Nullable @Min(1) @Max(5) Integer rating,
            @Nullable @Min(0) @Max(10) Integer areaRating) {
    }

    record ChangeRequest(@Nullable Pace pace, @Nullable Integer sessionsPerWeek, @Nullable RequestedStatus status) {
    }

    enum RequestedStatus {
        ACTIVE, PAUSED
    }

    @GetMapping
    Programmes overview(@CurrentUser UUID userId) {
        return programmes.overview(userId);
    }

    @GetMapping("/sessions/{id}")
    SessionContent session(@CurrentUser UUID userId, @PathVariable String id,
            @RequestParam(required = false) @Nullable String activityId) {
        return programmes.session(userId, id, activityId);
    }

    @PostMapping("/sessions/{id}/complete")
    Changed complete(@CurrentUser UUID userId, @PathVariable String id, @Valid @RequestBody CompleteRequest request) {
        programmes.complete(userId, id, new ProgrammeService.Completion(request.completionId(), request.durationSeconds(),
                request.activityId(), request.rating(), request.areaRating()));
        return changed(userId);
    }

    @PutMapping("/calm")
    Changed changeCalm(@CurrentUser UUID userId, @RequestBody ChangeRequest request) {
        return change(userId, Kind.CALM, request);
    }

    @PutMapping("/add-on")
    Changed changeAddOn(@CurrentUser UUID userId, @RequestBody ChangeRequest request) {
        return change(userId, Kind.ADD_ON, request);
    }

    @PostMapping("/add-ons/{area}/start")
    Changed start(@CurrentUser UUID userId, @PathVariable String area) {
        LifeArea lifeArea = Stream.of(LifeArea.values()).filter(one -> one.name().toLowerCase(Locale.ROOT).equals(area))
                .findFirst().orElseThrow(() -> ApiException.notFound("Add-on"));
        programmes.startAddOn(userId, lifeArea);
        return changed(userId);
    }

    @PostMapping("/add-ons/decline")
    Changed decline(@CurrentUser UUID userId) {
        programmes.declineAddOn(userId);
        return changed(userId);
    }

    private Changed change(UUID userId, Kind kind, ChangeRequest request) {
        Enrolment.Status status = request.status() == null ? null
                : request.status() == RequestedStatus.ACTIVE ? Enrolment.Status.ACTIVE : Enrolment.Status.PAUSED;
        programmes.change(userId, kind, new ProgrammeService.Change(request.pace(), request.sessionsPerWeek(), status));
        return changed(userId);
    }

    /** Read in its own transaction, so that it also shows what another request just saved. */
    private Changed changed(UUID userId) {
        return new Changed(programmes.overview(userId));
    }
}
