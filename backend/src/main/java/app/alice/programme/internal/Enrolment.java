package app.alice.programme.internal;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import app.alice.allocation.Allocation.Pace;
import app.alice.programme.internal.Programme.Kind;
import org.jspecify.annotations.Nullable;

/**
 * One user taking one programme once.
 *
 * @param leftPlan          the user moved from the Calm Programme to another plan. Coming back carries on from here
 * @param allocatedSessions sessions per week in the last plan the user accepted
 */
record Enrolment(UUID id, UUID userId, Kind kind, String programmeId, Status status, boolean leftPlan, Pace pace,
        int sessionsPerWeek, int allocatedSessions, LocalDate startedOn, Instant startedAt, @Nullable Instant endedAt,
        String releaseId) {

    enum Status {
        ACTIVE, PAUSED, FINISHED,
        /** The user started another add-on while this one was paused. */
        STOPPED
    }

    boolean ended() {
        return endedAt != null;
    }

    /** False while nothing new should open. Someone who finished can still do the optional sessions. */
    boolean open() {
        return !leftPlan && (status == Status.ACTIVE || status == Status.FINISHED);
    }

    Enrolment with(Status status) {
        return copy(status, leftPlan, pace, sessionsPerWeek, allocatedSessions, endedAt);
    }

    Enrolment ended(Status status, Instant at) {
        return copy(status, leftPlan, pace, sessionsPerWeek, allocatedSessions, at);
    }

    Enrolment withLeftPlan(boolean leftPlan) {
        return copy(status, leftPlan, pace, sessionsPerWeek, allocatedSessions, endedAt);
    }

    Enrolment withSessions(Pace pace, int sessionsPerWeek) {
        return copy(status, leftPlan, pace, sessionsPerWeek, allocatedSessions, endedAt);
    }

    Enrolment withAllocated(int allocatedSessions) {
        return copy(status, leftPlan, pace, sessionsPerWeek, allocatedSessions, endedAt);
    }

    private Enrolment copy(Status status, boolean leftPlan, Pace pace, int sessionsPerWeek, int allocatedSessions,
            @Nullable Instant endedAt) {
        return new Enrolment(id, userId, kind, programmeId, status, leftPlan, pace, sessionsPerWeek, allocatedSessions,
                startedOn, startedAt, endedAt, releaseId);
    }
}
