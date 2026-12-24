package app.alice.allocation.internal;

import java.util.List;

import app.alice.allocation.Allocation.FocusArea;
import app.alice.allocation.Allocation.Pace;
import app.alice.allocation.Allocation.Plan;

/** The part of a plan that the user agrees to. It never changes without them. */
record PlanChoice(Plan plan, List<FocusArea> focusAreas, Pace pace) {

    static final int MOST_FOCUS_AREAS = 2;

    PlanChoice {
        focusAreas = focusAreas.stream().distinct().sorted().toList();
        if (focusAreas.isEmpty() || focusAreas.size() > MOST_FOCUS_AREAS) {
            throw new IllegalArgumentException("A plan has one or two focus areas");
        }
    }

    /** True if the user would notice no difference. The Flexible Plan looks the same at either pace. */
    boolean looksLike(PlanChoice other) {
        return plan == other.plan && focusAreas.equals(other.focusAreas) && (plan != Plan.CALM || pace == other.pace);
    }
}
