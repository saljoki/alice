package app.alice.programme.internal;

import java.time.LocalDate;
import java.util.List;

import app.alice.allocation.Allocation.LifeArea;
import app.alice.allocation.Allocation.Pace;
import app.alice.plan.Activity;
import app.alice.programme.internal.Schedule.State;
import org.jspecify.annotations.Nullable;

/** What the client sees. */
final class ProgrammeView {

    private ProgrammeView() {
    }

    record Programmes(@Nullable Progress calm, @Nullable Progress addOn, @Nullable Offer addOnOffer) {

        static final Programmes NONE = new Programmes(null, null, null);
    }

    record Progress(String programmeId, String title, Status status, Pace pace, int sessionsPerWeek, int currentWeek,
            List<Week> weeks) {
    }

    enum Status {
        ACTIVE, PAUSED, FINISHED
    }

    record Week(int number, String theme, State state, @Nullable LocalDate opensOn, List<SessionLine> sessions) {
    }

    record SessionLine(String id, String title, boolean core, int minutes, State state) {
    }

    record Offer(List<OfferedArea> areas) {
    }

    record OfferedArea(LifeArea area, String title, String description) {
    }

    record SessionContent(String id, String title, int minutes, List<Part> parts, List<ActivitySummary> choices) {
    }

    /**
     * An activity, or a marker for something the client asks: the questionnaires that {@code /api/assessments/due}
     * lists, or one rating from 0 to 10 of the life area, sent back when the session is completed.
     */
    record Part(PartType type, @Nullable LifeArea area, @Nullable ActivitySummary activity,
            @Nullable VersionLine version, List<String> steps, List<String> prompts, List<Activity.Phase> rhythm,
            @Nullable String audioUrl, @Nullable String disclaimer, boolean draftContent) {

        static Part questions() {
            return marker(PartType.QUESTIONS, null);
        }

        static Part areaRating(LifeArea area) {
            return marker(PartType.AREA_RATING, area);
        }

        private static Part marker(PartType type, @Nullable LifeArea area) {
            return new Part(type, area, null, null, List.of(), List.of(), List.of(), null, null, false);
        }
    }

    enum PartType {
        ACTIVITY, QUESTIONS, AREA_RATING
    }

    record ActivitySummary(String id, String name, List<Activity.Pillar> pillars, Activity.Kind kind, int minutes,
            String summary) {

        static ActivitySummary of(Activity activity, Activity.Version version) {
            return new ActivitySummary(activity.id(), activity.name(), activity.pillars(), activity.kind(), version.minutes(),
                    activity.description());
        }
    }

    record VersionLine(String id, int minutes, boolean eyesOpen) {
    }
}
