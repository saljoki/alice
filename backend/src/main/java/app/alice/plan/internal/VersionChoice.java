package app.alice.plan.internal;

import java.util.List;
import java.util.function.Predicate;

import app.alice.allocation.Allocation;
import app.alice.plan.Activity;
import app.alice.plan.Activity.Version;
import app.alice.plan.internal.PlanConfig.Length;

/** Which version of an activity a user gets (R19 to R21, R23, D-48, D-70). */
final class VersionChoice {

    private VersionChoice() {
    }

    static Version choose(Activity activity, Allocation allocation, int minutesPerDay, Length rules) {
        List<Version> allowed = activity.versions().stream().filter(version -> allocation.imagery() || !version.imagery()).toList();
        allowed = preferring(version -> version.chair() == allocation.chairMovement(), allowed);

        if (allocation.shorterMeditations() && rules.shorterForHigherAnxiety().contains(activity.id())) {
            return preferring(Version::eyesOpen, allowed).getFirst();
        }
        if (minutesPerDay < rules.shortestBelowMinutes()) {
            return allowed.getFirst();
        }
        return allowed.stream().filter(version -> version.minutes() <= minutesPerDay).reduce((shorter, longer) -> longer)
                .orElse(allowed.getFirst());
    }

    private static List<Version> preferring(Predicate<Version> wish, List<Version> versions) {
        List<Version> matching = versions.stream().filter(wish).toList();
        return matching.isEmpty() ? versions : matching;
    }
}
