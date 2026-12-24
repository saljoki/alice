package app.alice.plan.internal;

import java.util.List;

import app.alice.plan.internal.PlanConfig.Learning;
import org.jspecify.annotations.Nullable;

/**
 * What one user has done with one activity.
 *
 * @param stressChanges  for each day it was done: stress the next day minus stress that day, where both are known
 * @param lastPlannedWeek number of the last week it was in the plan, even if it was swapped out. Null if never
 * @param lastSwappedToWeek number of the last week in which the user picked it. Null if never
 */
record Experience(List<Integer> ratings, List<Integer> stressChanges, @Nullable Integer lastPlannedWeek,
        @Nullable Integer lastSwappedToWeek) {

    static final Experience NONE = new Experience(List.of(), List.of(), null, null);

    boolean tried() {
        return lastPlannedWeek != null;
    }

    /** How well the activity suits the user, from 1 to 5, plus or minus the effect of stress (D-47). */
    double score(Learning rules, boolean recommended) {
        double start = recommended ? rules.startingRatingWhenRecommended() : rules.startingRating();
        double sum = rules.startingRatings() * start + ratings.stream().mapToInt(Integer::intValue).sum();
        double average = sum / (rules.startingRatings() + ratings.size());
        if (stressChanges.size() < rules.stressAfterCompletions()) {
            return average;
        }
        double change = stressChanges.stream().mapToInt(Integer::intValue).average().orElseThrow();
        return average - Math.clamp(change, -rules.stressLimit(), rules.stressLimit());
    }
}
