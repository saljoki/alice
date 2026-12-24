package app.alice.plan.internal;

import java.util.List;
import java.util.Objects;
import java.util.Set;

import app.alice.allocation.Allocation.Condition;
import app.alice.plan.Activity;
import app.alice.plan.Activity.Kind;
import app.alice.plan.Activity.OfferedIn;
import app.alice.plan.Activity.Phase;
import app.alice.plan.Activity.Pillar;
import app.alice.plan.Activity.Status;
import app.alice.plan.Activity.Version;
import org.jspecify.annotations.Nullable;

/** One file in {@code config/catalogue}. The format is explained at the top of {@code flexible-plan.yaml}. */
record CatalogueFile(@Nullable Status status, List<Entry> activities) {

    record Entry(String id, String name, String description, List<Pillar> pillars, Kind kind, Set<OfferedIn> offeredIn,
            @Nullable Set<Condition> recommendedFor, List<String> evidence, @Nullable Status status,
            @Nullable List<String> steps, @Nullable List<String> prompts, @Nullable List<Phase> rhythm,
            @Nullable String rhythmFrom, List<VersionEntry> versions) {

        Activity toActivity(@Nullable Status fileStatus, @Nullable List<Phase> borrowedRhythm) {
            return new Activity(id, name, description, pillars, kind, offeredIn, orEmpty(recommendedFor),
                    versions.stream().map(version -> version.toVersion(this, borrowedRhythm)).toList(), evidence,
                    status != null ? status : Objects.requireNonNull(fileStatus, () -> id + " has no status"));
        }
    }

    record VersionEntry(String id, int minutes, @Nullable Boolean eyesOpen, @Nullable Boolean imagery,
            @Nullable Boolean chair, @Nullable List<String> steps, @Nullable List<String> prompts,
            @Nullable List<Phase> rhythm, @Nullable String audio) {

        private Version toVersion(Entry entry, @Nullable List<Phase> borrowedRhythm) {
            return new Version(id, minutes, Boolean.TRUE.equals(eyesOpen), Boolean.TRUE.equals(imagery),
                    Boolean.TRUE.equals(chair), firstGiven(steps, entry.steps), firstGiven(prompts, entry.prompts),
                    firstGiven(rhythm, entry.rhythm, borrowedRhythm), audio);
        }
    }

    @SafeVarargs
    private static <T> List<T> firstGiven(@Nullable List<T>... lists) {
        for (List<T> list : lists) {
            if (list != null) {
                return list;
            }
        }
        return List.of();
    }

    private static <T> Set<T> orEmpty(@Nullable Set<T> set) {
        return set == null ? Set.of() : set;
    }
}
