package app.alice.programme.internal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import app.alice.allocation.Allocation.LifeArea;
import app.alice.config.ConfigFiles;
import app.alice.plan.Activity.Status;
import app.alice.programme.internal.Programme.AreaRating;
import app.alice.programme.internal.Programme.Kind;
import app.alice.programme.internal.Programme.Part;
import app.alice.programme.internal.Programme.Session;
import app.alice.programme.internal.Programme.SessionsPerWeek;
import app.alice.programme.internal.Programme.Week;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Every programme in {@code config/programmes}, and how they adapt to a profile. */
@Component
class ProgrammeFiles {

    private final Map<String, Programme> programmes = new LinkedHashMap<>();
    private final Programme calm;
    private final AddOnsFile addOns;
    private final Variants variants;

    ProgrammeFiles(ConfigFiles files) {
        CalmFile calmFile = files.load("programmes/calm.yaml", CalmFile.class);
        this.calm = new Programme("calm", Kind.CALM, null, calmFile.title(), calmFile.sessionsPerWeek(), calmFile.weeks());
        this.addOns = files.load("programmes/add-ons.yaml", AddOnsFile.class);
        this.variants = files.load("programmes/variants.yaml", Variants.class);
        programmes.put(calm.id(), calm);
        for (Area area : addOns.areas()) {
            Programme addOn = addOns.programmeFor(area);
            programmes.put(addOn.id(), addOn);
        }
    }

    Programme calm() {
        return calm;
    }

    Programme addOn(LifeArea area) {
        return programme(addOnId(area));
    }

    Programme programme(String id) {
        return Objects.requireNonNull(programmes.get(id), id);
    }

    List<Programme> all() {
        return List.copyOf(programmes.values());
    }

    Optional<Programme> programmeOf(String sessionId) {
        return programmes.values().stream().filter(programme -> programme.session(sessionId).isPresent()).findFirst();
    }

    Area area(LifeArea area) {
        return addOns.areas().stream().filter(entry -> entry.area() == area).findFirst().orElseThrow();
    }

    int offerAtRating() {
        return addOns.offerAtRating();
    }

    Variants variants() {
        return variants;
    }

    private static String addOnId(LifeArea area) {
        return "add_on_" + area.name().toLowerCase(Locale.ROOT);
    }

    record CalmFile(Status status, String title, SessionsPerWeek sessionsPerWeek, List<Week> weeks) {
    }

    /** All add-ons share most sessions. Each life area brings its own learn piece and its own practical module. */
    record AddOnsFile(Status status, int offerAtRating, SessionsPerWeek sessionsPerWeek, AreaRating ratingAtStart,
            List<SharedWeek> weeks, List<Area> areas) {

        AddOnsFile {
            if (offerAtRating < 1 || offerAtRating > 10) {
                throw new IllegalArgumentException("Life areas are rated 0 to 10");
            }
            if (!EnumSet.allOf(LifeArea.class).equals(EnumSet.copyOf(areas.stream().map(Area::area).toList()))
                    || areas.size() != LifeArea.values().length) {
                throw new IllegalArgumentException("Exactly one add-on for each of " + Arrays.toString(LifeArea.values()));
            }
        }

        Programme programmeFor(Area area) {
            List<Week> own = weeks.stream().map(week -> {
                List<Session> sessions = new ArrayList<>(week.sessions());
                if (week.startsWith() != null) {
                    sessions.addFirst(week.startsWith() == OwnSession.LEARN ? withRating(area.learn()) : area.module());
                }
                return new Week(week.theme(), sessions);
            }).toList();
            return new Programme(addOnId(area.area()), Kind.ADD_ON, area.area(), area.title(), sessionsPerWeek, own);
        }

        private Session withRating(Session learn) {
            List<Part> parts = new ArrayList<>(learn.parts());
            parts.addFirst(new Part(null, null, null, null, null, ratingAtStart));
            return new Session(learn.id(), learn.title(), learn.titleIfReplaced(), learn.optional(), learn.evidence(), parts);
        }
    }

    record SharedWeek(String theme, @Nullable OwnSession startsWith, List<Session> sessions) {
    }

    enum OwnSession {
        LEARN, MODULE
    }

    record Area(LifeArea area, String title, String description, Session learn, Session module) {
    }
}
