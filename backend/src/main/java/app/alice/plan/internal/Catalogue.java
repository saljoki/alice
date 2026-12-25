package app.alice.plan.internal;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import app.alice.config.ConfigFiles;
import app.alice.plan.Activities;
import app.alice.plan.Activity;
import app.alice.plan.Activity.Kind;
import app.alice.plan.Activity.OfferedIn;
import app.alice.plan.Activity.Phase;
import app.alice.plan.Activity.Phase.Breath;
import app.alice.plan.Activity.Version;
import app.alice.plan.internal.CatalogueFile.Entry;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Every activity from every file in {@code config/catalogue}. A mistake in any of them stops the start-up. */
@Component
class Catalogue implements Activities {

    /** The least time per day a user can choose, so every activity in the weekly plan must have a version that fits. */
    private static final int LEAST_MINUTES_PER_DAY = 15;

    private final Map<String, Activity> activities;

    Catalogue(ConfigFiles files) {
        this.activities = read(files.loadAll("catalogue/*.yaml", CatalogueFile.class));
    }

    @Override
    public Optional<Activity> find(String activityId) {
        return Optional.ofNullable(activities.get(activityId));
    }

    @Override
    public List<Activity> offeredIn(OfferedIn place) {
        return activities.values().stream().filter(activity -> activity.offeredIn().contains(place)).toList();
    }

    /** For an ID that comes from our own config or database. */
    Activity get(String activityId) {
        return find(activityId).orElseThrow(() -> new IllegalStateException("Not in the catalogue: " + activityId));
    }

    static Map<String, Activity> read(List<CatalogueFile> files) {
        Map<String, Entry> entries = new LinkedHashMap<>();
        for (CatalogueFile file : files) {
            for (Entry entry : file.activities()) {
                check(entries.put(entry.id(), entry) == null, entry.id(), "is there twice");
            }
        }
        Map<String, Activity> activities = new LinkedHashMap<>();
        for (CatalogueFile file : files) {
            for (Entry entry : file.activities()) {
                Activity activity = entry.toActivity(file.status(), rhythmFrom(entry, entries));
                validate(activity);
                activities.put(activity.id(), activity);
            }
        }
        return activities;
    }

    private static @Nullable List<Phase> rhythmFrom(Entry entry, Map<String, Entry> entries) {
        if (entry.rhythmFrom() == null) {
            return null;
        }
        Entry source = entries.get(entry.rhythmFrom());
        check(source != null && source.rhythm() != null, entry.id(), "takes its rhythm from an activity without one");
        return source.rhythm();
    }

    private static void validate(Activity activity) {
        String id = activity.id();
        check(id.matches("[A-Z]{3}-\\d{2}"), id, "is not a valid ID");
        check(!activity.name().isBlank() && !activity.description().isBlank(), id, "needs a name and a description");
        check(isBetween(1, activity.pillars().size(), 2) && isDistinct(activity.pillars()), id, "needs one or two pillars");
        check(!activity.offeredIn().isEmpty(), id, "is offered nowhere");
        check(!activity.evidence().isEmpty() && activity.evidence().stream().allMatch(evidence -> evidence.matches("E\\d{2}")),
                id, "needs an evidence ID");

        List<Version> versions = activity.versions();
        check(!versions.isEmpty() && isDistinct(versions.stream().map(Version::id).toList()), id, "needs versions with their own IDs");
        check(versions.equals(versions.stream().sorted((a, b) -> a.minutes() - b.minutes()).toList()), id, "must list its shortest version first");
        for (Version version : versions) {
            check(isBetween(1, version.minutes(), 60), id, "has a version with an impossible length");
            check(!contentOf(activity.kind(), version).isEmpty(), id, "has a version without content");
            check(version.rhythm().isEmpty() || isBreath(version.rhythm()), id, "has an invalid rhythm");
        }
        if (activity.offeredIn().contains(OfferedIn.FLEXIBLE_PLAN)) {
            check(versions.stream().anyMatch(version -> version.minutes() <= LEAST_MINUTES_PER_DAY && !version.imagery() && !version.chair()),
                    id, "needs a version that everyone has time for and can do");
        }
        if (activity.offeredIn().contains(OfferedIn.SOS)) {
            check(versions.stream().allMatch(version -> version.minutes() <= 5), id, "is too long for SOS");
        }
    }

    private static List<?> contentOf(Kind kind, Version version) {
        return switch (kind) {
            case BREATHING -> version.rhythm();
            case JOURNAL -> version.prompts();
            case GUIDED, AWAY, LEARN -> version.steps();
        };
    }

    /** At least one breath in and one out, and every part says which it is, how it reads and how long it takes. */
    private static boolean isBreath(List<Phase> rhythm) {
        return rhythm.stream().map(Phase::kind).collect(Collectors.toSet()).containsAll(Set.of(Breath.IN, Breath.OUT))
                && rhythm.stream().allMatch(phase -> phase.kind() != null && phase.label() != null && !phase.label().isBlank()
                        && phase.seconds() > 0);
    }

    private static boolean isBetween(int least, int value, int most) {
        return least <= value && value <= most;
    }

    private static boolean isDistinct(Collection<?> values) {
        Set<?> distinct = new HashSet<>(values);
        return distinct.size() == values.size();
    }

    private static void check(boolean valid, String activityId, String problem) {
        if (!valid) {
            throw new IllegalArgumentException("Catalogue: " + activityId + " " + problem);
        }
    }
}
