package app.alice.plan.internal;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import app.alice.plan.Activity;
import app.alice.plan.Activity.Kind;
import app.alice.plan.Activity.OfferedIn;
import app.alice.plan.Activity.Phase;
import app.alice.plan.Activity.Phase.Breath;
import app.alice.plan.Activity.Pillar;
import app.alice.plan.Activity.Status;
import app.alice.plan.Activity.Version;
import app.alice.plan.internal.CatalogueFile.Entry;
import app.alice.plan.internal.CatalogueFile.VersionEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static app.alice.plan.internal.TestPlan.CATALOGUE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class CatalogueTest {

    @Test
    void holdsTheActivitiesOfTheFirstRelease() {
        assertThat(CATALOGUE.offeredIn(OfferedIn.FLEXIBLE_PLAN)).extracting(Activity::id).contains("MOV-05", "CAL-01", "CAL-02", "CAL-03",
                "CAL-04", "CAL-05", "CAL-06", "CAL-07", "CAL-08", "CAL-09", "CAL-10", "CAL-11");
        assertThat(CATALOGUE.offeredIn(OfferedIn.SOS)).extracting(Activity::id).contains("SOS-01", "SOS-02", "SOS-03");
        assertThat(CATALOGUE.find("XXX-99")).isEmpty();
        TestPlan.CONFIG.checkAgainst(CATALOGUE);
    }

    @Test
    void sosUsesTheRhythmsOfTheBreathingActivities() {
        assertThat(rhythm("SOS-01")).isEqualTo(rhythm("CAL-03")).extracting(Phase::seconds).containsExactly(4.0, 4.0, 4.0, 4.0);
        assertThat(rhythm("SOS-02")).isEqualTo(rhythm("CAL-05")).hasSize(3);
        assertThat(rhythm("SOS-03")).isEqualTo(rhythm("CAL-04"));
        assertThat(rhythm("CAL-04").stream().mapToDouble(Phase::seconds).sum()).as("6 breaths a minute").isEqualTo(10);
    }

    @Test
    void everyPartOfARhythmSaysWhatTheBreathDoes() {
        assertThat(rhythm("CAL-03")).extracting(Phase::kind).containsExactly(Breath.IN, Breath.HOLD, Breath.OUT, Breath.HOLD);
        assertThat(rhythm("CAL-04")).extracting(Phase::kind).containsExactly(Breath.IN, Breath.OUT);
        assertThat(rhythm("CAL-05")).extracting(Phase::kind).containsExactly(Breath.IN, Breath.IN, Breath.OUT);
    }

    static Stream<Arguments> mistakes() {
        return Stream.of(
                arguments("is not a valid ID", entry("cal-1", List.of(Pillar.CALM), Kind.GUIDED, List.of("E15"), step(10))),
                arguments("needs one or two pillars", entry("CAL-90", List.of(), Kind.GUIDED, List.of("E15"), step(10))),
                arguments("needs one or two pillars", entry("CAL-90", List.of(Pillar.CALM, Pillar.CALM), Kind.GUIDED, List.of("E15"), step(10))),
                arguments("needs an evidence ID", entry("CAL-90", List.of(Pillar.CALM), Kind.GUIDED, List.of(), step(10))),
                arguments("without content", entry("CAL-90", List.of(Pillar.CALM), Kind.JOURNAL, List.of("E15"), step(10))),
                arguments("without content", entry("CAL-90", List.of(Pillar.CALM), Kind.BREATHING, List.of("E15"), step(10))),
                arguments("invalid rhythm", breathing(new Phase(null, "Breathe in", 4), new Phase(Breath.IN, "In", 4), new Phase(Breath.OUT, "Out", 4))),
                arguments("invalid rhythm", breathing(new Phase(Breath.IN, null, 4), new Phase(Breath.OUT, "Out", 4))),
                arguments("invalid rhythm", breathing(new Phase(Breath.IN, "In", 4), new Phase(Breath.OUT, "Out", 0))),
                arguments("invalid rhythm", breathing(new Phase(Breath.IN, "In", 4), new Phase(Breath.HOLD, "Hold", 4))),
                arguments("shortest version first", entry("CAL-90", List.of(Pillar.CALM), Kind.GUIDED, List.of("E15"), step(20), step(10))),
                arguments("everyone has time for", entry("CAL-90", List.of(Pillar.CALM), Kind.GUIDED, List.of("E15"), step(16))),
                arguments("impossible length", entry("CAL-90", List.of(Pillar.CALM), Kind.GUIDED, List.of("E15"), step(0))),
                arguments("versions with their own IDs", entry("CAL-90", List.of(Pillar.CALM), Kind.GUIDED, List.of("E15"), step(10), step(10))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("mistakes")
    void aMistakeStopsTheStartUp(String problem, Entry mistake) {
        assertThatIllegalArgumentException().isThrownBy(() -> read(mistake)).withMessageContaining(problem);
    }

    @Test
    void anIdCanBeUsedOnlyOnceAcrossFiles() {
        Entry entry = entry("CAL-90", List.of(Pillar.CALM), Kind.GUIDED, List.of("E15"), step(10));
        CatalogueFile file = new CatalogueFile(Status.DRAFT, List.of(entry));

        assertThat(Catalogue.read(List.of(file))).containsOnlyKeys("CAL-90");
        assertThatIllegalArgumentException().isThrownBy(() -> Catalogue.read(List.of(file, file))).withMessageContaining("is there twice");
    }

    private static void read(Entry entry) {
        Catalogue.read(List.of(new CatalogueFile(Status.DRAFT, List.of(entry))));
    }

    private static Entry entry(String id, List<Pillar> pillars, Kind kind, List<String> evidence, VersionEntry... versions) {
        return new Entry(id, "Name", "Description", pillars, kind, Set.of(OfferedIn.FLEXIBLE_PLAN), null, evidence, null, null, null, null, null,
                List.of(versions));
    }

    private static VersionEntry step(int minutes) {
        return new VersionEntry("v" + minutes, minutes, null, null, null, List.of("A step"), null, null);
    }

    private static Entry breathing(Phase... rhythm) {
        return entry("CAL-90", List.of(Pillar.CALM), Kind.BREATHING, List.of("E17"),
                new VersionEntry("v5", 5, null, null, null, null, null, List.of(rhythm)));
    }

    private static List<Phase> rhythm(String activityId) {
        return CATALOGUE.get(activityId).versions().stream().map(Version::rhythm).distinct().reduce((a, b) -> {
            throw new AssertionError("Every version has the same rhythm");
        }).orElseThrow();
    }
}
