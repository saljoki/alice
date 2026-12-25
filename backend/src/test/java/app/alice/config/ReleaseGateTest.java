package app.alice.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class ReleaseGateTest {

    private static final EvidenceFile EVIDENCE = new EvidenceFile(List.of(
            entry("E01", "A. Reviewer", LocalDate.of(2026, 12, 1)), entry("E02", null, null)), List.of(),
            List.of(new EvidenceFile.Exemption("questionnaires/exempt.yaml", "Our own question", "A. Reviewer", LocalDate.of(2026, 12, 1))));
    private static final Release.Offered NOTHING = new Release.Offered(false, false, false);
    private static final Release.Offered EVERYTHING = new Release.Offered(true, true, true);

    private final ApplicationContextRunner app = new ApplicationContextRunner()
            .withBean(ConfigFiles.class).withBean(ReleaseGate.class);

    @Test
    void theApplicationRefusesToStartWithDraftsAndNamesThem() {
        app.withBean(ReleaseCheck.class, () -> () -> List.of("the wording of pss10 is missing")).run(context ->
                assertThat(context).getFailure().rootCause()
                        .hasMessageContaining("safety.yaml: status is draft")
                        .hasMessageContaining("retention.yaml: status is draft")
                        .hasMessageContaining("the wording of pss10 is missing"));
    }

    @Test
    void theSettingForLocalRunsAndStagingOnlyWarnsWithTheCount(CapturedOutput output) {
        app.withPropertyValues("alice.release.allow-draft=true").run(context -> assertThat(context).hasNotFailed());

        assertThat(output).containsPattern("WARN .*contains drafts: \\d+ blockers");
    }

    @Test
    void approvedValuesWithSignedEvidenceAreNoBlocker() {
        assertThat(blockers(Map.of("status", "approved", "evidence", List.of("E01"), "stressAtLeast", 9))).isEmpty();
    }

    @Test
    void findsEveryKindOfBlockerHoweverDeeplyItIsNested() {
        Object tree = Map.of("status", "approved", "rules", List.of(
                Map.of("id", "R01", "variants", List.of(Map.of("status", "draft"))),
                Map.of("evidence", Arrays.asList("E01", "E02", "E99")),
                Map.of("id", "R03", "evidence", List.of()),
                Map.of("id", "R04", "evidence", "E02")));

        assertThat(blockers(tree)).containsExactly(
                "rules.yaml > rules > R01 > variants > 1: status is draft",
                "rules.yaml > rules > 2: evidence E02 isn't signed off",
                "rules.yaml > rules > 2: evidence E99 isn't in evidence.yaml",
                "rules.yaml > rules > R03: no evidence and no agreed exemption",
                "rules.yaml > rules > R04: evidence E02 isn't signed off");
    }

    /** Otherwise a new file that nobody thought of marking as a draft would reach real people. */
    @Test
    void aFileThatNeverMentionsAStatusIsABlocker() {
        assertThat(blockers(Map.of("rules", List.of(Map.of("id", "R01", "evidence", List.of("E01"))))))
                .containsExactly("rules.yaml: no status, so nobody has approved it");
        assertThat(blockers(Map.of("rules", List.of(Map.of("id", "R01", "status", "approved"))))).isEmpty();
        assertThat(blockers(Map.of("week", Map.of("maxSlots", 3), "disclaimer", Map.of("status", "approved"))))
                .as("only a part of it is approved").containsExactly("rules.yaml: no status, so nobody has approved it");
        assertThat(SignOffs.missing(Map.of("release.yaml", Map.of("version", "1.0.0"), "evidence.yaml", Map.of("entries", List.of())),
                EVIDENCE, NOTHING)).isEmpty();
    }

    @Test
    void onlyTheExactWordApprovedCounts() {
        for (Object status : Arrays.asList("Approved", "reviewed", true, null)) {
            assertThat(blockers(java.util.Collections.singletonMap("status", status))).hasSize(1);
        }
    }

    @Test
    void aSignOffNeedsBothANameAndADate() {
        assertThatIllegalArgumentException().isThrownBy(() -> entry("E03", "A. Reviewer", null));
        assertThatIllegalArgumentException().isThrownBy(() -> entry("E03", " ", LocalDate.of(2026, 12, 1)));
    }

    @Test
    void theRegisterHoldsAll34EntriesOfTheSpec() {
        List<EvidenceFile.Entry> entries = new ConfigFiles().load("evidence.yaml", EvidenceFile.class).entries();

        assertThat(entries).hasSize(34).extracting(EvidenceFile.Entry::id).contains("E01", "E34").doesNotHaveDuplicates();
    }

    @ParameterizedTest
    @CsvSource({"questionnaires/pss10.yaml", "tone.yaml", "allocation.yaml > needBand", "catalogue/sos.yaml > activities > 1",
            "programmes/calm.yaml > weeks > 1", "evidence.yaml > others > 1"})
    void aRuleMeasureOrActivityThatNamesNoEvidenceIsABlocker(String where) {
        String file = where.replaceFirst(" > .*", "");
        Map<String, Object> bare = Map.of("status", "approved", "parts", List.of());
        Object tree = switch (file) {
            case "allocation.yaml" -> Map.of("needBand", bare);
            case "catalogue/sos.yaml" -> Map.of("activities", List.of(bare));
            case "programmes/calm.yaml" -> Map.of("weeks", List.of(bare));
            case "evidence.yaml" -> Map.of("others", List.of(bare));
            default -> bare;
        };
        assertThat(SignOffs.missing(Map.of(file, tree), EVIDENCE, EVERYTHING))
                .containsExactly(where + ": no evidence and no agreed exemption");
    }

    @Test
    void anAgreedExemptionReplacesTheEvidenceButNotTheApproval() {
        assertThat(SignOffs.missing(Map.of("questionnaires/exempt.yaml", Map.of("status", "draft", "evidence", List.of())),
                EVIDENCE, NOTHING)).containsExactly("questionnaires/exempt.yaml: status is draft");
        assertThat(SignOffs.missing(Map.of("questionnaires/exempt.yaml", Map.of("status", "approved", "evidence", List.of("E02"))),
                EVIDENCE, NOTHING)).containsExactly("questionnaires/exempt.yaml: evidence E02 isn't signed off");
        assertThatIllegalArgumentException().isThrownBy(() -> new EvidenceFile.Exemption("tone.yaml", "Agreed", "", LocalDate.of(2026, 12, 1)));
        assertThatIllegalArgumentException().isThrownBy(() -> new EvidenceFile.Exemption("tone.yaml", " ", "A. Reviewer", LocalDate.of(2026, 12, 1)));
        assertThatIllegalArgumentException().isThrownBy(() -> new EvidenceFile.Exemption("tone.yaml", "Agreed", "A. Reviewer", null));
    }

    // The real config

    /** PLAN.md, L-7: the 21 entries that science has to sign off for R1. */
    @Test
    void theFirstReleaseNeedsTheEvidenceOfWhatItUsesAndNoMore() {
        assertThat(unsignedEvidence(NOTHING)).containsExactly("E01", "E02", "E03", "E04", "E07", "E08", "E09", "E10", "E11",
                "E12", "E14", "E15", "E16", "E17", "E18", "E19", "E20", "E22", "E23", "E24", "E27");
        assertThat(unsignedEvidence(EVERYTHING)).contains("E05", "E06", "E25", "E28", "E29", "E30", "E31", "E32", "E33", "E34");
    }

    @Test
    void draftsOfAProgrammeThatIsOffOnlyCountOnceItIsOn() {
        assertThat(blockingPlaces(NOTHING)).doesNotContain("programmes/calm.yaml", "programmes/add-ons.yaml",
                "programmes/variants.yaml", "catalogue/programmes.yaml", "questionnaires/vviq.yaml",
                "questionnaires/life_areas.yaml", "questionnaires/mcoi.yaml", "allocation.yaml > addOn",
                "allocation.yaml > imagery", "allocation.yaml > chairMovement", "evidence.yaml > others > M14");
        assertThat(blockingPlaces(new Release.Offered(true, false, false))).contains("programmes/calm.yaml",
                "programmes/variants.yaml", "catalogue/programmes.yaml", "catalogue/programmes.yaml > activities > CAL-12",
                "questionnaires/vviq.yaml", "allocation.yaml > imagery", "allocation.yaml > chairMovement", "evidence.yaml > others > M14")
                .doesNotContain("programmes/add-ons.yaml", "catalogue/programmes.yaml > activities > CAL-24",
                        "questionnaires/life_areas.yaml", "questionnaires/mcoi.yaml", "allocation.yaml > addOn");
        assertThat(blockingPlaces(new Release.Offered(false, true, false))).contains("programmes/add-ons.yaml",
                "programmes/variants.yaml", "catalogue/programmes.yaml", "catalogue/programmes.yaml > activities > CAL-24",
                "questionnaires/life_areas.yaml", "allocation.yaml > addOn")
                .doesNotContain("programmes/calm.yaml", "catalogue/programmes.yaml > activities > CAL-12", "questionnaires/vviq.yaml");
        assertThat(blockingPlaces(new Release.Offered(false, false, true))).contains("questionnaires/mcoi.yaml",
                "questionnaires/vviq.yaml", "questionnaires/life_areas.yaml", "allocation.yaml > imagery");
    }

    @Test
    void whatEveryReleaseUsesAlwaysCounts() {
        assertThat(blockingPlaces(NOTHING)).contains("safety.yaml", "plan.yaml", "plan.yaml > exerciseDisclaimer", "tone.yaml",
                "texts.yaml", "consents.yaml", "retention.yaml", "assessment.yaml", "checkin.yaml", "account.yaml",
                "identity.yaml", "analytics.yaml", "catalogue/flexible-plan.yaml", "catalogue/sos.yaml",
                "questionnaires/pss10.yaml", "questionnaires/safety_question.yaml", "questionnaires/fitness.yaml",
                "allocation.yaml > needBand", "allocation.yaml > timeCommitment", "evidence.yaml > others > S1");
    }

    /** An unknown switch, place or file must never hide a draft. */
    @Test
    void whatTheGateDoesNotKnowCounts() {
        Object asked = Map.of("status", "approved", "occasions", Map.of("onboarding", List.of(Map.of("id", "new", "offeredWith", List.of("groups")))));
        Map<String, Object> draft = Map.of("id", "new", "status", "draft", "evidence", List.of("E01"), "items", List.of());

        assertThat(SignOffs.missing(Map.of("assessment.yaml", asked, "questionnaires/new.yaml", draft), EVIDENCE, NOTHING)).hasSize(1);
        assertThat(SignOffs.missing(Map.of("questionnaires/new.yaml", draft), EVIDENCE, NOTHING)).hasSize(1);
        assertThat(SignOffs.missing(Map.of("programmes/run.yaml", draft), EVIDENCE, NOTHING)).hasSize(1);
        assertThat(SignOffs.missing(Map.of("catalogue/run.yaml", Map.of("status", "draft", "activities", List.of(
                Map.of("id", "MOV-01", "offeredIn", List.of("start_to_run"), "evidence", List.of("E01"))))), EVIDENCE, NOTHING)).hasSize(1);
    }

    private static List<String> realBlockers(Release.Offered offered) {
        ConfigFiles files = new ConfigFiles();
        return SignOffs.missing(files.trees(), files.load("evidence.yaml", EvidenceFile.class), offered);
    }

    private static Set<String> blockingPlaces(Release.Offered offered) {
        return realBlockers(offered).stream().map(blocker -> blocker.substring(0, blocker.lastIndexOf(": "))).collect(Collectors.toSet());
    }

    private static Set<String> unsignedEvidence(Release.Offered offered) {
        return realBlockers(offered).stream().filter(blocker -> blocker.endsWith("isn't signed off"))
                .map(blocker -> blocker.replaceAll(".*evidence (E\\d\\d) isn't.*", "$1")).collect(Collectors.toCollection(TreeSet::new));
    }

    private static List<String> blockers(Object tree) {
        return SignOffs.missing(Map.of("rules.yaml", tree), EVIDENCE, NOTHING);
    }

    private static EvidenceFile.Entry entry(String id, String name, LocalDate date) {
        return new EvidenceFile.Entry(id, "R01", "A claim", "A source", null, "Validation", "Direct", name, date);
    }
}
