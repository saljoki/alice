package app.alice.plan.internal;

import java.time.Instant;
import java.util.UUID;

import app.alice.common.CurrentUser;
import app.alice.plan.internal.PlanViews.ActivitySession;
import app.alice.plan.internal.PlanViews.Alternatives;
import app.alice.plan.internal.PlanViews.History;
import app.alice.plan.internal.PlanViews.WeekView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class PlanController {

    private final PlanService plans;

    PlanController(PlanService plans) {
        this.plans = plans;
    }

    record SwapRequest(@NotNull String activityId) {
    }

    record CompleteRequest(@NotNull UUID completionId, @NotNull @Min(0) @Max(86_400) Integer durationSeconds,
            @Nullable @Min(0) @Max(1_440) Integer minutesWalked, boolean stoppedEarly, @Nullable String activityId,
            @Nullable Instant finishedAt) {
    }

    record RatingRequest(@NotNull @Min(1) @Max(5) Integer rating) {
    }

    @GetMapping("/plan/week")
    WeekView week(@CurrentUser UUID userId) {
        return plans.week(userId);
    }

    @GetMapping("/plan/slots/{slotId}/alternatives")
    Alternatives alternatives(@CurrentUser UUID userId, @PathVariable UUID slotId) {
        return new Alternatives(plans.alternatives(userId, slotId));
    }

    @PostMapping("/plan/slots/{slotId}/swap")
    WeekView swap(@CurrentUser UUID userId, @PathVariable UUID slotId, @Valid @RequestBody SwapRequest request) {
        return plans.swap(userId, slotId, request.activityId());
    }

    @PostMapping("/plan/slots/{slotId}/skip")
    WeekView skip(@CurrentUser UUID userId, @PathVariable UUID slotId) {
        return plans.skip(userId, slotId);
    }

    @GetMapping("/plan/slots/{slotId}/session")
    ActivitySession session(@CurrentUser UUID userId, @PathVariable UUID slotId) {
        return plans.session(userId, slotId);
    }

    @PostMapping("/plan/slots/{slotId}/complete")
    WeekView complete(@CurrentUser UUID userId, @PathVariable UUID slotId, @Valid @RequestBody CompleteRequest request) {
        return plans.complete(userId, slotId, new PlanService.Completion(request.completionId(), request.durationSeconds(),
                request.minutesWalked(), request.stoppedEarly(), request.activityId(), request.finishedAt()));
    }

    @PostMapping("/plan/slots/{slotId}/rating")
    WeekView rate(@CurrentUser UUID userId, @PathVariable UUID slotId, @Valid @RequestBody RatingRequest request) {
        return plans.rate(userId, slotId, request.rating());
    }

    /** @param before ID of the last item the client already has */
    @GetMapping("/history")
    History history(@CurrentUser UUID userId, @RequestParam(required = false) @Nullable UUID before,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return new History(plans.history(userId, before, limit));
    }
}
