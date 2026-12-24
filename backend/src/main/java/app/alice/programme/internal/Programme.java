package app.alice.programme.internal;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import app.alice.allocation.Allocation.LifeArea;
import app.alice.allocation.Allocation.Pace;
import app.alice.assessment.ScoreKey;
import org.jspecify.annotations.Nullable;

/** Ordered sessions over several weeks. The Calm Programme and every add-on are one of these, read from YAML. */
record Programme(String id, Kind kind, @Nullable LifeArea area, String title, SessionsPerWeek sessionsPerWeek,
        List<Week> weeks) {

    Programme {
        Set<String> ids = new HashSet<>();
        for (Week week : weeks) {
            if (week.sessions().stream().noneMatch(Session::core)) {
                throw new IllegalArgumentException(id + ": a week without core sessions would open the next one at once");
            }
            for (Session session : week.sessions()) {
                if (!ids.add(session.id())) {
                    throw new IllegalArgumentException(id + ": session " + session.id() + " appears twice");
                }
            }
        }
        if (weeks.isEmpty()) {
            throw new IllegalArgumentException(id + " has no weeks");
        }
        weeks = List.copyOf(weeks);
    }

    enum Kind {
        CALM, ADD_ON
    }

    Optional<Session> session(String sessionId) {
        return weeks.stream().flatMap(week -> week.sessions().stream()).filter(session -> session.id().equals(sessionId))
                .findFirst();
    }

    /**
     * The weeks as this user lives them. A week with more core sessions than the user does in a week is spread over
     * several, which is how an add-on takes 4 weeks at the standard pace and 8 at the gentler one (R22).
     */
    List<Week> weeksAt(int perWeek) {
        List<Week> spread = new ArrayList<>();
        for (Week week : weeks) {
            List<Session> sessions = new ArrayList<>();
            int cores = 0;
            for (Session session : week.sessions()) {
                if (session.core() && cores == perWeek) {
                    spread.add(new Week(week.theme(), sessions));
                    sessions = new ArrayList<>();
                    cores = 0;
                }
                sessions.add(session);
                cores += session.core() ? 1 : 0;
            }
            spread.add(new Week(week.theme(), sessions));
        }
        return spread;
    }

    record Week(String theme, List<Session> sessions) {

        Week {
            sessions = List.copyOf(sessions);
        }
    }

    /**
     * @param titleIfReplaced used when the profile replaces one of the activities the title speaks of
     */
    record Session(String id, String title, @Nullable String titleIfReplaced, @Nullable Boolean optional, List<String> evidence,
            List<Part> parts) {

        Session {
            if (parts.isEmpty() || evidence.isEmpty()) {
                throw new IllegalArgumentException(id + " needs parts and evidence");
            }
            if (parts.stream().filter(part -> part.options().size() > 1).count() > 1) {
                throw new IllegalArgumentException(id + ": the user can choose one activity in a session, not several");
            }
        }

        /** Core sessions decide when the next week opens. Optional ones never do. */
        boolean core() {
            return !Boolean.TRUE.equals(optional);
        }
    }

    /**
     * One step of a session: an activity, a choice of activities, a match to the profile, questions or a rating.
     *
     * @param versions  only with {@code activity}: the versions that suit this point in the programme
     * @param anyOf     several activities, of which the user picks one
     * @param byProfile the breathing or journalling activity that suits the user
     * @param questions questionnaires that belong in this session, if they are due
     * @param areaRating how much the add-on's life area weighs on the user now, from 0 to 10
     */
    record Part(@Nullable String activity, @Nullable List<String> versions, @Nullable List<Option> anyOf,
            @Nullable ByProfile byProfile, @Nullable Questions questions, @Nullable AreaRating areaRating) {

        Part {
            if (Stream.of(activity, anyOf, byProfile, questions, areaRating).filter(Objects::nonNull).count() != 1
                    || versions != null && activity == null || anyOf != null && anyOf.size() < 2) {
                throw new IllegalArgumentException("A part is one activity, a choice of several, a profile match, questions or a rating");
            }
        }

        /** The activities named here. Empty for a profile match, questions and a rating. */
        List<Option> options() {
            return activity != null ? List.of(new Option(activity, versions)) : anyOf != null ? anyOf : List.of();
        }
    }

    enum ByProfile {
        BREATHING, JOURNALLING
    }

    /** @param versions the versions that suit this point in the programme. Empty means all of them */
    record Option(String activity, @Nullable List<String> versions) {

        Option {
            versions = versions == null ? List.of() : List.copyOf(versions);
        }
    }

    /** The set of questionnaires is due when any of these measures was last answered this many days ago or earlier. */
    record Questions(List<ScoreKey> measures, int afterDays) {
    }

    /** Asked when the last rating of the life area is this many days old or older. */
    record AreaRating(int afterDays) {
    }

    /** How many sessions a week each pace means. The user may choose any number from gentler to standard. */
    record SessionsPerWeek(int standard, int gentler) {

        SessionsPerWeek {
            if (gentler < 1 || standard < gentler) {
                throw new IllegalArgumentException("Gentler must be at least 1 and at most standard");
            }
        }

        int at(Pace pace) {
            return pace == Pace.GENTLER ? gentler : standard;
        }

        boolean allows(int sessions) {
            return sessions >= gentler && sessions <= standard;
        }

        int nearest(int sessions) {
            return Math.clamp(sessions, gentler, standard);
        }

        Pace paceFor(int sessions, Pace current) {
            return sessions == gentler ? Pace.GENTLER : sessions == standard ? Pace.STANDARD : current;
        }
    }
}
