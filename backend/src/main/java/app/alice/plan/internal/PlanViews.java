package app.alice.plan.internal;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import app.alice.plan.Activity;
import app.alice.plan.Activity.Kind;
import app.alice.plan.Activity.Phase;
import app.alice.plan.Activity.Pillar;
import app.alice.plan.Activity.Version;
import app.alice.plan.internal.PlanStore.SlotStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/** What the plan endpoints return. */
final class PlanViews {

    private PlanViews() {
    }

    enum WeekStatus {
        ACTIVE, NONE
    }

    /**
     * Without a Flexible Plan there is only the status.
     *
     * @param doneEver every activity the user has finished since they started, repeats included (D-57)
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record WeekView(WeekStatus status, @Nullable LocalDate weekStart, @Nullable LocalDate weekEnd, @Nullable Integer done,
            @Nullable Integer total, @Nullable Integer doneEver, @Nullable List<SlotView> slots) {

        static final WeekView NONE = new WeekView(WeekStatus.NONE, null, null, null, null, null, null);
    }

    record SlotView(UUID id, int position, SlotStatus status, @Nullable Integer rating, ActivitySummary activity) {
    }

    record ActivitySummary(String id, String name, List<Pillar> pillars, Kind kind, int minutes, String summary) {

        static ActivitySummary of(Activity activity, Version version) {
            return new ActivitySummary(activity.id(), activity.name(), activity.pillars(), activity.kind(), version.minutes(),
                    activity.description());
        }
    }

    record Alternatives(List<ActivitySummary> alternatives) {
    }

    record ActivitySession(UUID slotId, ActivitySummary activity, VersionView version, List<String> steps, List<String> prompts,
            List<Phase> rhythm, @Nullable String audioUrl, @Nullable String disclaimer, boolean draftContent) {
    }

    record VersionView(String id, int minutes, boolean eyesOpen) {
    }

    record History(List<HistoryItem> items) {
    }

    record HistoryItem(UUID id, String activityName, List<Pillar> pillars, LocalDate completedOn, int minutes,
            @Nullable Integer rating) {
    }
}
