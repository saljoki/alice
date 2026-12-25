package app.alice.programme.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

import app.alice.allocation.Allocation;
import app.alice.plan.Activity;
import app.alice.plan.Activity.Status;
import app.alice.plan.Activity.Version;
import app.alice.programme.internal.Programme.AreaRating;
import app.alice.programme.internal.Programme.ByProfile;
import app.alice.programme.internal.Programme.Option;
import app.alice.programme.internal.Programme.Part;
import app.alice.programme.internal.Programme.Questions;
import app.alice.programme.internal.Programme.Session;
import org.jspecify.annotations.Nullable;

/**
 * Turns a session into what one user gets: the right breathing exercise, versions that suit the profile, and lengths
 * that fit the time they have.
 *
 * @param logs the logs whose format follows the journalling type (R17)
 */
record Variants(Status status, int shortestVersionsBelowMinutes, int extendedPracticeMinutesAtLeast, String exerciseDisclaimer,
        Breathing breathing, Journalling journalling, Set<String> logs, Journalling logFormats,
        List<Substitution> substitutions) {

    record Breathing(Option box, Option resonance, Option cyclicSighing) {

        Option forType(Allocation.Breathing type) {
            return switch (type) {
                case BOX -> box;
                case RESONANCE -> resonance;
                case CYCLIC_SIGHING -> cyclicSighing;
            };
        }
    }

    record Journalling(String expressive, String gratitude, String bestPossibleSelf, String briefPrompted) {

        String forType(Allocation.Journalling type) {
            return switch (type) {
                case EXPRESSIVE -> expressive;
                case GRATITUDE -> gratitude;
                case BEST_POSSIBLE_SELF -> bestPossibleSelf;
                case BRIEF_PROMPTED -> briefPrompted;
            };
        }
    }

    /** @param use one activity, or several when the user should decide */
    record Substitution(String activity, When when, List<Option> use) {
    }

    enum When {
        /** R19 */
        NO_IMAGERY,
        /** R22 */
        HEALTH_ADD_ON,
        /** R21 and R23 */
        EXTENDED_PRACTICE_NOT_SUGGESTED
    }

    /** @param healthAddOn an add-on about health worries is under way */
    record Person(Allocation allocation, boolean healthAddOn) {
    }

    /**
     * @param minutes of the activities only. While the user still has to choose, the length with the first choice
     * @param choices when not empty, the user picks one of these and it becomes a part
     * @param picked  the activity the user picked, or null if there was no choice or no valid pick
     */
    record Prepared(String title, int minutes, List<PreparedPart> parts, List<Chosen> choices, @Nullable String picked) {
    }

    /** Exactly one of these is set. */
    record PreparedPart(@Nullable Chosen activity, @Nullable Questions questions, @Nullable AreaRating areaRating) {
    }

    record Chosen(Activity activity, Version version) {
    }

    /** @param pick the activity the user picked in a session that offers a choice, or null */
    Prepared prepare(Session session, Person person, Function<String, Activity> catalogue, @Nullable String pick) {
        boolean replaced = false;
        List<List<Option>> slots = new ArrayList<>();
        for (Part part : session.parts()) {
            if (part.questions() != null || part.areaRating() != null) {
                slots.add(List.of());
                continue;
            }
            List<Option> asked = part.byProfile() == null ? part.options() : byProfile(part.byProfile(), person.allocation());
            List<Option> options = substitute(asked, person);
            replaced |= !options.equals(asked);
            slots.add(options);
        }

        int timeLeft = person.allocation().minutesPerDay();
        int shortestOfLaterParts = slots.stream().mapToInt(slot -> shortest(slot, catalogue)).sum();
        int minutes = 0;
        List<PreparedPart> parts = new ArrayList<>();
        List<Chosen> choices = List.of();
        String validPick = null;
        for (int i = 0; i < slots.size(); i++) {
            List<Option> slot = slots.get(i);
            if (slot.isEmpty()) {
                parts.add(new PreparedPart(null, session.parts().get(i).questions(), session.parts().get(i).areaRating()));
                continue;
            }
            shortestOfLaterParts -= shortest(slot, catalogue);
            int available = timeLeft - shortestOfLaterParts;
            List<Chosen> chosen = slot.stream().map(option -> choose(option, person.allocation(), available, catalogue)).toList();
            Optional<Chosen> picked = chosen.stream().filter(one -> one.activity().id().equals(pick)).findFirst();
            Chosen taken = picked.orElse(chosen.getFirst());
            if (chosen.size() > 1 && picked.isEmpty()) {
                choices = chosen;
            } else {
                parts.add(new PreparedPart(taken, null, null));
            }
            if (chosen.size() > 1 && picked.isPresent()) {
                validPick = pick;
            }
            minutes += taken.version().minutes();
            timeLeft -= taken.version().minutes();
        }
        String title = replaced && session.titleIfReplaced() != null ? session.titleIfReplaced() : session.title();
        return new Prepared(title, minutes, parts, choices, validPick);
    }

    private List<Option> byProfile(ByProfile match, Allocation allocation) {
        return match == ByProfile.BREATHING
                ? List.of(breathing.forType(allocation.breathing()))
                : allocation.journalling().stream().map(type -> new Option(journalling.forType(type), null)).toList();
    }

    private List<Option> substitute(List<Option> options, Person person) {
        Map<String, Option> result = new LinkedHashMap<>();
        for (Option option : options) {
            List<Option> use = substitutions.stream()
                    .filter(entry -> entry.activity().equals(option.activity()) && holds(entry.when(), person))
                    .findFirst()
                    .map(entry -> entry.use().stream()
                            .map(other -> other.versions().isEmpty() ? new Option(other.activity(), option.versions()) : other)
                            .toList())
                    .orElse(List.of(option));
            use.forEach(one -> result.putIfAbsent(one.activity(), one));
        }
        return List.copyOf(result.values());
    }

    private boolean holds(When when, Person person) {
        Allocation allocation = person.allocation();
        return switch (when) {
            case NO_IMAGERY -> !allocation.imagery();
            case HEALTH_ADD_ON -> person.healthAddOn();
            case EXTENDED_PRACTICE_NOT_SUGGESTED ->
                allocation.shorterMeditations() || allocation.minutesPerDay() < extendedPracticeMinutesAtLeast;
        };
    }

    private Chosen choose(Option option, Allocation allocation, int minutesAvailable, Function<String, Activity> catalogue) {
        Activity activity = catalogue.apply(option.activity());
        List<Version> versions = versions(option, activity);
        if (logs.contains(activity.id())) {
            String format = logFormats.forType(allocation.journalling().getFirst());
            versions = versions.stream().filter(version -> version.id().equals(format)).toList();
        }
        versions = preferring(versions, version -> version.chair() == allocation.chairMovement());
        versions = preferring(versions, version -> allocation.imagery() || !version.imagery());
        // R21 is about practices with the eyes closed. It comes before R19, which only makes imagery possible.
        boolean shorter = allocation.shorterMeditations() && !versions.stream().allMatch(Version::eyesOpen);
        if (shorter) {
            versions = preferring(versions, Version::eyesOpen);
        }
        versions = preferring(versions, version -> version.imagery() == allocation.imagery());
        if (shorter || allocation.minutesPerDay() < shortestVersionsBelowMinutes) {
            return new Chosen(activity, versions.getFirst());
        }
        List<Version> fitting = versions.stream().filter(version -> version.minutes() <= minutesAvailable).toList();
        return new Chosen(activity, fitting.isEmpty() ? versions.getFirst() : fitting.getLast());
    }

    private static List<Version> versions(Option option, Activity activity) {
        List<Version> allowed = activity.versions().stream()
                .filter(version -> option.versions().isEmpty() || option.versions().contains(version.id())).toList();
        if (allowed.isEmpty()) {
            throw new IllegalStateException(activity.id() + " has none of the versions " + option.versions());
        }
        return allowed;
    }

    private static List<Version> preferring(List<Version> versions, Predicate<Version> wanted) {
        List<Version> matching = versions.stream().filter(wanted).toList();
        return matching.isEmpty() ? versions : matching;
    }

    private static int shortest(List<Option> options, Function<String, Activity> catalogue) {
        return options.stream().mapToInt(option -> versions(option, catalogue.apply(option.activity())).getFirst().minutes())
                .min().orElse(0);
    }
}
