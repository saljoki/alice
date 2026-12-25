package app.alice.programme.internal;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import app.alice.allocation.Allocation.LifeArea;
import app.alice.assessment.Assessments.DatedScore;
import org.jspecify.annotations.Nullable;

/** Which add-ons to offer (R11, R22). */
final class AddOnOffer {

    private AddOnOffer() {
    }

    /** An add-on the user finished. */
    record Finished(LifeArea area, Instant startedAt) {
    }

    /**
     * Only the highest rating counts, and a tie leaves the choice to the user. The exception is right after an add-on
     * whose life area is still rated high: then the user can repeat it or pick any other area rated high.
     *
     * @param ratings    the latest rating of each life area. Areas never rated are absent
     * @param declinedAt when the user last said no. Older ratings don't lead to an offer again
     * @param finished   newest first. An area counts again only once it was rated after its add-on started
     * @param skip       an area whose add-on is paused, or null
     */
    static List<LifeArea> areas(Map<LifeArea, DatedScore> ratings, int offerAtRating, @Nullable Instant declinedAt,
            List<Finished> finished, @Nullable LifeArea skip) {
        List<LifeArea> high = ratings.entrySet().stream()
                .filter(entry -> entry.getValue().value() >= offerAtRating && entry.getKey() != skip)
                .filter(entry -> declinedAt == null || entry.getValue().completedAt().isAfter(declinedAt))
                .filter(entry -> finished.stream().filter(addOn -> addOn.area() == entry.getKey())
                        .allMatch(addOn -> entry.getValue().completedAt().isAfter(addOn.startedAt())))
                .sorted(Comparator.comparing((Map.Entry<LifeArea, DatedScore> entry) -> -entry.getValue().value())
                        .thenComparing(Map.Entry::getKey))
                .map(Map.Entry::getKey).toList();
        if (high.isEmpty() || !finished.isEmpty() && high.contains(finished.getFirst().area())) {
            return high;
        }
        int highest = ratings.get(high.getFirst()).value();
        return high.stream().filter(area -> ratings.get(area).value() == highest).toList();
    }
}
