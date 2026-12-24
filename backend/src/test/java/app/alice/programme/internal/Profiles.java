package app.alice.programme.internal;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import app.alice.allocation.Allocation;
import app.alice.allocation.Allocation.Breathing;
import app.alice.allocation.Allocation.FocusArea;
import app.alice.allocation.Allocation.Journalling;
import app.alice.allocation.Allocation.Need;
import app.alice.allocation.Allocation.Pace;
import app.alice.allocation.Allocation.Plan;

/** Allocations for tests. Change one thing at a time with the {@code with} methods. */
record Profiles(Plan plan, Pace pace, int sessionsPerWeek, int minutesPerDay, Breathing breathing,
        List<Journalling> journalling, boolean shorterMeditations, boolean imagery, boolean chairMovement) {

    static final Profiles PLAIN = new Profiles(Plan.CALM, Pace.STANDARD, 5, 60, Breathing.CYCLIC_SIGHING,
            List.of(Journalling.BRIEF_PROMPTED), false, false, false);

    Profiles withPlan(Plan plan) {
        return new Profiles(plan, pace, sessionsPerWeek, minutesPerDay, breathing, journalling, shorterMeditations, imagery, chairMovement);
    }

    Profiles withPace(Pace pace, int sessionsPerWeek) {
        return new Profiles(plan, pace, sessionsPerWeek, minutesPerDay, breathing, journalling, shorterMeditations, imagery, chairMovement);
    }

    Profiles withMinutes(int minutesPerDay) {
        return new Profiles(plan, pace, sessionsPerWeek, minutesPerDay, breathing, journalling, shorterMeditations, imagery, chairMovement);
    }

    Profiles withBreathing(Breathing breathing) {
        return new Profiles(plan, pace, sessionsPerWeek, minutesPerDay, breathing, journalling, shorterMeditations, imagery, chairMovement);
    }

    Profiles withJournalling(Journalling... journalling) {
        return new Profiles(plan, pace, sessionsPerWeek, minutesPerDay, breathing, List.of(journalling), shorterMeditations, imagery, chairMovement);
    }

    Profiles withShorterMeditations() {
        return new Profiles(plan, pace, sessionsPerWeek, minutesPerDay, breathing, journalling, true, imagery, chairMovement);
    }

    Profiles withImagery() {
        return new Profiles(plan, pace, sessionsPerWeek, minutesPerDay, breathing, journalling, shorterMeditations, true, chairMovement);
    }

    Profiles withChairMovement() {
        return new Profiles(plan, pace, sessionsPerWeek, minutesPerDay, breathing, journalling, shorterMeditations, imagery, true);
    }

    Allocation allocation() {
        Instant now = Instant.parse("2026-01-05T09:00:00Z");
        return new Allocation(UUID.randomUUID(), Need.ELEVATED, plan, pace, List.of(FocusArea.CALM), breathing, journalling,
                shorterMeditations, imagery, chairMovement, Set.of(), List.of(), sessionsPerWeek, minutesPerDay, "test", now, now);
    }
}
