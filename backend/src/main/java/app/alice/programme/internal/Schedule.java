package app.alice.programme.internal;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import app.alice.programme.internal.Programme.Session;
import app.alice.programme.internal.Programme.Week;
import org.jspecify.annotations.Nullable;

/**
 * What is open today. Worked out from the completions each time, so nothing has to be moved when a user misses a week,
 * pauses or changes pace.
 *
 * <p>The next week opens when the core sessions are done and 7 days have passed since this one opened. Within a week, a
 * session opens when the core sessions before it are done. Once open, a session stays open.
 */
record Schedule(List<WeekState> weeks, int currentWeek, boolean finished) {

    enum State {
        DONE, OPEN, LOCKED
    }

    /** @param opensOn when it opened or will open, or null while that depends on sessions still to be done */
    record WeekState(int number, String theme, State state, @Nullable LocalDate opensOn, List<SessionState> sessions) {
    }

    record SessionState(Session session, State state) {
    }

    /**
     * @param doneOn the local day on which each session was first done
     * @param active false while the user has paused or left the programme: nothing new is open then
     */
    static Schedule of(List<Week> weeks, LocalDate startedOn, Map<String, LocalDate> doneOn, LocalDate today, boolean active) {
        List<WeekState> states = new ArrayList<>();
        // Someone who travelled west can be back on the day before they started.
        LocalDate opensOn = startedOn.isAfter(today) ? today : startedOn;
        int current = 1;
        boolean finished = true;
        for (Week week : weeks) {
            // A session done before a pace change or a journey across time zones never becomes locked again.
            LocalDate firstDone = week.sessions().stream().map(session -> doneOn.get(session.id())).filter(Objects::nonNull)
                    .min(LocalDate::compareTo).orElse(null);
            if (firstDone != null && (opensOn == null || firstDone.isBefore(opensOn))) {
                opensOn = firstDone;
            }
            boolean opened = firstDone != null || opensOn != null && !opensOn.isAfter(today);
            LocalDate lastCoreDone = null;
            boolean coresDone = true;
            List<SessionState> sessions = new ArrayList<>();
            for (Session session : week.sessions()) {
                LocalDate done = doneOn.get(session.id());
                sessions.add(new SessionState(session, done != null ? State.DONE
                        : active && opened && coresDone ? State.OPEN : State.LOCKED));
                if (session.core()) {
                    coresDone &= done != null;
                    lastCoreDone = later(lastCoreDone, done);
                }
            }
            int number = states.size() + 1;
            states.add(new WeekState(number, week.theme(),
                    coresDone ? State.DONE : active && opened ? State.OPEN : State.LOCKED,
                    opened || active ? opensOn : null, sessions));
            if (opened) {
                current = number;
            }
            finished &= coresDone;
            opensOn = opened && coresDone ? later(opensOn.plusWeeks(1), lastCoreDone) : null;
        }
        return new Schedule(states, current, finished);
    }

    State stateOf(String sessionId) {
        return weeks.stream().flatMap(week -> week.sessions().stream())
                .filter(session -> session.session().id().equals(sessionId)).findFirst().orElseThrow().state();
    }

    private static @Nullable LocalDate later(@Nullable LocalDate first, @Nullable LocalDate second) {
        return first == null ? second : second == null || first.isAfter(second) ? first : second;
    }
}
