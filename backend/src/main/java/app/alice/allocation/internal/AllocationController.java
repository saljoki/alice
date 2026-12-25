package app.alice.allocation.internal;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import app.alice.allocation.Allocation.FocusArea;
import app.alice.allocation.Allocation.Pace;
import app.alice.allocation.Allocation.Plan;
import app.alice.allocation.Copy;
import app.alice.common.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AllocationController {

    private final AllocationService allocations;
    private final Copy copy;

    AllocationController(AllocationService allocations, Copy copy) {
        this.allocations = allocations;
        this.copy = copy;
    }

    @GetMapping("/api/allocation")
    AllocationService.Overview overview(@CurrentUser UUID userId) {
        return allocations.overview(userId);
    }

    /** Without a body, the plan is accepted as offered. */
    @PostMapping("/api/allocation/offers/{id}/accept")
    Answer accept(@CurrentUser UUID userId, @PathVariable UUID id, @RequestBody(required = false) @Valid @Nullable Accept body) {
        return new Answer(body == null ? allocations.accept(userId, id, null, null)
                : allocations.accept(userId, id, body.plan(), body.focusAreas()));
    }

    @PostMapping("/api/allocation/offers/{id}/decline")
    Answer decline(@CurrentUser UUID userId, @PathVariable UUID id) {
        return new Answer(allocations.decline(userId, id));
    }

    @PutMapping("/api/allocation/current")
    Answer change(@CurrentUser UUID userId, @RequestBody @Valid Change body) {
        return new Answer(allocations.change(userId, body.plan(), body.focusAreas(), body.pace()));
    }

    @GetMapping("/api/copy")
    Map<String, String> copy(@CurrentUser UUID userId) {
        return copy.textsFor(userId);
    }

    record Accept(@Nullable @Size(min = 1, max = PlanChoice.MOST_FOCUS_AREAS) List<@NotNull FocusArea> focusAreas,
            @Nullable Plan plan) {
    }

    record Change(@Nullable Plan plan,
            @Nullable @Size(min = 1, max = PlanChoice.MOST_FOCUS_AREAS) List<@NotNull FocusArea> focusAreas,
            @Nullable Pace pace) {
    }

    record Answer(AllocationService.@Nullable CurrentPlan current) {
    }
}
