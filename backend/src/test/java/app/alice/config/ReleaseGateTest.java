package app.alice.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class ReleaseGateTest {

    private static final EvidenceFile EVIDENCE = new EvidenceFile(List.of(
            entry("E01", "A. Reviewer", LocalDate.of(2026, 12, 1)), entry("E02", null, null)));

    private final ApplicationContextRunner app = new ApplicationContextRunner()
            .withBean(ConfigFiles.class).withBean(ReleaseGate.class);

    @Test
    void theApplicationRefusesToStartWithDraftsAndNamesThem() {
        app.withBean(ReleaseCheck.class, () -> () -> List.of("the wording of pss10 is missing")).run(context ->
                assertThat(context).getFailure().rootCause()
                        .hasMessageContaining("safety.yaml: status is draft")
                        .hasMessageContaining("retention.yaml: status is draft")
                        .hasMessageContaining("alice.questionnaire-texts isn't set")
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
        Object tree = Map.of("rules", List.of(
                Map.of("id", "R01", "variants", List.of(Map.of("status", "draft"))),
                Map.of("evidence", Arrays.asList("E01", "E02", "E99")),
                Map.of("id", "R03", "evidence", List.of()),
                Map.of("id", "R04", "evidence", "E02")));

        assertThat(blockers(tree)).containsExactly(
                "rules.yaml > rules > R01 > variants > 1: status is draft",
                "rules.yaml > rules > 2: evidence E02 isn't signed off",
                "rules.yaml > rules > 2: evidence E99 isn't in evidence.yaml",
                "rules.yaml > rules > R03: evidence is empty",
                "rules.yaml > rules > R04: evidence E02 isn't signed off");
    }

    /** Otherwise a new file that nobody thought of marking as a draft would reach real people. */
    @Test
    void aFileThatNeverMentionsAStatusIsABlocker() {
        assertThat(blockers(Map.of("rules", List.of(Map.of("id", "R01", "evidence", List.of("E01"))))))
                .containsExactly("rules.yaml: no status, so nobody has approved it");
        assertThat(blockers(Map.of("rules", List.of(Map.of("id", "R01", "status", "approved"))))).isEmpty();
        assertThat(SignOffs.missing(Map.of("release.yaml", Map.of("version", "1.0.0"), "evidence.yaml", Map.of("entries", List.of())),
                EVIDENCE)).isEmpty();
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

    private static List<String> blockers(Object tree) {
        return SignOffs.missing(Map.of("rules.yaml", tree), EVIDENCE);
    }

    private static EvidenceFile.Entry entry(String id, String name, LocalDate date) {
        return new EvidenceFile.Entry(id, "R01", "A claim", "A source", "Validation", "Direct", name, date);
    }
}
