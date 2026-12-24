package app.alice.plan.internal;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import app.alice.checkin.Checkins.Checkin;
import app.alice.plan.internal.PlanStore.DoneOn;

/** What the daily check-ins say about each activity. Missed days are left out, never guessed. */
final class StressHistory {

    private StressHistory() {
    }

    /** By activity: how stress changed from each day it was done to the next (D-47). */
    static Map<String, List<Integer>> changesAfter(List<DoneOn> daysDone, List<Checkin> checkins) {
        Map<LocalDate, Integer> stress = checkins.stream().collect(Collectors.toMap(Checkin::date, Checkin::stress));
        Map<String, List<Integer>> changes = new HashMap<>();
        for (DoneOn done : daysDone) {
            Integer before = stress.get(done.date());
            Integer after = stress.get(done.date().plusDays(1));
            if (before != null && after != null) {
                changes.computeIfAbsent(done.activityId(), id -> new ArrayList<>()).add(after - before);
            }
        }
        return changes;
    }
}
