package app.alice.programme.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import app.alice.config.ConfigFiles;
import app.alice.plan.Activities;
import app.alice.plan.Activity;
import app.alice.plan.Activity.Kind;
import app.alice.plan.Activity.OfferedIn;
import app.alice.plan.Activity.Pillar;
import app.alice.plan.Activity.Status;
import app.alice.plan.Activity.Version;
import org.springframework.beans.BeanUtils;

/** The real content files, read without the plan module. */
class TestCatalogue implements Activities {

    private final Map<String, Activity> activities = new LinkedHashMap<>();

    TestCatalogue(ConfigFiles files) {
        for (Map<?, ?> file : files.loadAll("catalogue/*.yaml", Map.class)) {
            for (Map<?, ?> entry : list(file.get("activities"))) {
                Activity activity = activity(entry);
                activities.put(activity.id(), activity);
            }
        }
        standIn("MOV-05", Kind.AWAY, "short:10", "medium:20", "long:30");
        standIn("CAL-01", Kind.GUIDED, "short:10", "long:20");
        standIn("CAL-02", Kind.GUIDED, "phrases-short:10", "phrases-long:20");
        standIn("CAL-03", Kind.BREATHING, "standard:5");
        standIn("CAL-04", Kind.BREATHING, "short:10", "long:20");
        standIn("CAL-05", Kind.BREATHING, "standard:5");
        standIn("CAL-06", Kind.AWAY, "short:10", "medium:20", "long:30");
        standIn("CAL-07", Kind.AWAY, "short:10", "medium:20");
        standIn("CAL-08", Kind.JOURNAL, "standard:15", "long:20");
        standIn("CAL-09", Kind.JOURNAL, "short:5", "long:10");
        standIn("CAL-10", Kind.JOURNAL, "standard:15", "long:20");
        standIn("CAL-11", Kind.JOURNAL, "standard:5");
    }

    static ConfigFiles configFiles() {
        try {
            return BeanUtils.instantiateClass(ConfigFiles.class.getDeclaredConstructor());
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public Optional<Activity> find(String activityId) {
        return Optional.ofNullable(activities.get(activityId));
    }

    @Override
    public List<Activity> offeredIn(OfferedIn place) {
        return activities.values().stream().filter(activity -> activity.offeredIn().contains(place)).toList();
    }

    /** For activities that belong to the Flexible Plan, while its file isn't there yet. */
    private void standIn(String id, Kind kind, String... versions) {
        List<Version> all = new ArrayList<>();
        for (String version : versions) {
            String[] parts = version.split(":");
            boolean eyesOpen = kind != Kind.GUIDED || parts[0].equals("short");
            all.add(new Version(parts[0], Integer.parseInt(parts[1]), eyesOpen, false, false, List.of("Step"), List.of(),
                    List.of(), null));
        }
        activities.putIfAbsent(id, new Activity(id, id, id, List.of(id.startsWith("MOV") ? Pillar.MOVE : Pillar.CALM), kind,
                Set.of(OfferedIn.FLEXIBLE_PLAN), Set.of(), all, List.of("E15"), Status.DRAFT));
    }

    private static Activity activity(Map<?, ?> entry) {
        List<Version> versions = list(entry.get("versions")).stream().map(version -> new Version(
                (String) version.get("id"), (Integer) version.get("minutes"), Boolean.TRUE.equals(version.get("eyesOpen")),
                Boolean.TRUE.equals(version.get("imagery")), Boolean.TRUE.equals(version.get("chair")),
                strings(version.get("steps") != null ? version.get("steps") : entry.get("steps")),
                strings(version.get("prompts") != null ? version.get("prompts") : entry.get("prompts")), List.of(), null)).toList();
        return new Activity((String) entry.get("id"), (String) entry.get("name"), (String) entry.get("description"),
                strings(entry.get("pillars")).stream().map(pillar -> Pillar.valueOf(pillar.toUpperCase())).toList(),
                Kind.valueOf(((String) entry.get("kind")).toUpperCase()), Set.of(), Set.of(), versions,
                strings(entry.get("evidence")), Status.DRAFT);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<?, ?>> list(Object value) {
        return (List<Map<?, ?>>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<String> strings(Object value) {
        return value == null ? List.of() : (List<String>) value;
    }
}
