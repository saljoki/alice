package app.alice.plan.internal;

import java.util.List;
import java.util.Map;
import java.util.Set;

import app.alice.allocation.Allocation.Breathing;
import app.alice.allocation.Allocation.Condition;
import app.alice.allocation.Allocation.FocusArea;
import app.alice.allocation.Allocation.Journalling;
import app.alice.plan.Activity;
import app.alice.plan.Activity.Kind;
import app.alice.plan.Activity.OfferedIn;
import app.alice.plan.Activity.Pillar;
import app.alice.plan.Activity.Status;
import org.jspecify.annotations.Nullable;

/** {@code config/plan.yaml}. */
record PlanConfig(Status status, Week week, int lateSyncDays, List<SlotOrder> slots, Map<Breathing, String> breathing,
        Map<Journalling, String> journalling, List<ExtraPillar> extraPillars, Length length, Learning learning,
        Map<Breathing, String> sos, Disclaimer exerciseDisclaimer) {

    PlanConfig {
        check(lateSyncDays >= 0, "lateSyncDays");
        for (Breathing type : Breathing.values()) {
            check(breathing.containsKey(type) && sos.containsKey(type), "no activity for breathing type " + type);
        }
        for (Journalling type : Journalling.values()) {
            check(journalling.containsKey(type), "no activity for journalling type " + type);
        }
        List<Set<FocusArea>> combinations = slots.stream().map(order -> Set.copyOf(order.focusAreas())).toList();
        for (FocusArea one : FocusArea.values()) {
            for (FocusArea other : FocusArea.values()) {
                Set<FocusArea> areas = Set.copyOf(List.of(one, other).stream().distinct().toList());
                check(combinations.stream().filter(areas::equals).count() == 1, "needs one slot order for " + areas);
            }
        }
        for (SlotOrder order : slots) {
            check(order.order().size() == week.maxSlots(), "needs " + week.maxSlots() + " slots for " + order.focusAreas());
        }
    }

    record Week(int maxSlots, int firstWeekMinDays) {
        Week {
            check(maxSlots >= 1 && maxSlots <= 7, "maxSlots");
            check(firstWeekMinDays >= 1 && firstWeekMinDays <= 7, "firstWeekMinDays");
        }
    }

    record SlotOrder(List<FocusArea> focusAreas, List<SlotType> order) {
    }

    /** @param activity set when only this one will do */
    record SlotType(Pillar pillar, @Nullable String activity) {
    }

    record ExtraPillar(String activity, Pillar pillar, Condition when) {
    }

    record Length(int shortestBelowMinutes, Set<String> shorterForHigherAnxiety) {
    }

    record Learning(int startingRatings, double startingRating, double startingRatingWhenRecommended, double minimumScore,
            int stressAfterCompletions, double stressLimit, int checkinsConsidered) {
        Learning {
            check(startingRatings >= 1, "startingRatings");
            check(startingRating <= startingRatingWhenRecommended && startingRatingWhenRecommended <= 5, "starting ratings");
            check(minimumScore >= 1 && minimumScore < startingRating, "an activity nobody has rated must stay above minimumScore");
            check(stressAfterCompletions >= 1 && stressLimit >= 0 && checkinsConsidered >= 1, "learning from stress");
        }
    }

    record Disclaimer(Status status, String text) {
    }

    /** Every activity that this file names must exist and be used for what the catalogue offers it for. */
    void checkAgainst(Catalogue catalogue) {
        breathing.values().forEach(id -> check(isA(catalogue, id, Kind.BREATHING, OfferedIn.FLEXIBLE_PLAN), id));
        journalling.values().forEach(id -> check(isA(catalogue, id, Kind.JOURNAL, OfferedIn.FLEXIBLE_PLAN), id));
        sos.values().forEach(id -> check(isA(catalogue, id, Kind.BREATHING, OfferedIn.SOS), id));
        extraPillars.forEach(extra -> catalogue.get(extra.activity()));
        length.shorterForHigherAnxiety().forEach(catalogue::get);
        slots.stream().flatMap(order -> order.order().stream()).filter(slot -> slot.activity() != null)
                .forEach(slot -> check(catalogue.get(slot.activity()).pillars().contains(slot.pillar()), slot.activity()));
        for (Pillar pillar : Pillar.values()) {
            check(catalogue.offeredIn(OfferedIn.FLEXIBLE_PLAN).stream().anyMatch(a -> a.pillars().contains(pillar)),
                    "no activity for " + pillar);
        }
    }

    private static boolean isA(Catalogue catalogue, String id, Kind kind, OfferedIn place) {
        Activity activity = catalogue.get(id);
        return activity.kind() == kind && activity.offeredIn().contains(place);
    }

    private static void check(boolean valid, String problem) {
        if (!valid) {
            throw new IllegalArgumentException("plan.yaml: " + problem);
        }
    }
}
