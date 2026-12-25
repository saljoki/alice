package app.alice.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Keeps {@code docs/sign-off} complete and up to date. To write the files again, run
 * {@code ./mvnw test -Dtest=SignOffDocumentTest -Dsign-off.write=true} and look at what changed.
 */
class SignOffDocumentTest {

    private static final Path FOLDER = Path.of("../docs/sign-off");

    /** What reviewers don't have to read. Anything else that this release uses must be in the documents. */
    private static final Pattern NOT_FOR_REVIEWERS = Pattern.compile(String.join("|",
            // Technical settings, and values that don't matter in this release
            ".* > (id|type|status|kind|dimension|key|schema|offeredIn > \\d|offeredWith > \\d|once)",
            "questionnaires/.* > (version|items > \\w+ > number)|release.yaml > .*|retention.yaml > .* > name",
            ".*clockToleranceMinutes|account.yaml > (oldestAge|daysPerWeek > step|(heightCm|weightKg) > .*)",
            "analytics.yaml > (client > .*|reports > onboardingSteps > .*|events > .* > (clientMaySend|optional|min|max|pattern|values > \\d))",
            "identity.yaml > (signup > validMinutes|session > touchMinutes|limits > .*)",
            // Our own labels for questions whose wording is licensed, or that are shown in full
            "questionnaires/.* > (topic|title)",
            // The instructions say it, or it is the same as in the weekly plan
            "catalogue/.* > (eyesOpen|short > minutes|standard > minutes)|catalogue/sos.yaml > .* > pillars > 1",
            // Only what this release refers to, which SignOffTables.evidence() works out
            "evidence.yaml > .*"));

    private static SignOffDocument document;

    @BeforeAll
    static void writeTheDocuments() throws IOException {
        document = new SignOffDocument(new ConfigFiles());
        if (Boolean.getBoolean("sign-off.write")) {
            Files.createDirectories(FOLDER);
            for (var file : document.documents().entrySet()) {
                Files.writeString(FOLDER.resolve(file.getKey()), file.getValue());
            }
        }
    }

    @Test
    void theFilesSayWhatTheConfigSays() throws IOException {
        for (var file : document.documents().entrySet()) {
            Path path = FOLDER.resolve(file.getKey());
            assertThat(Files.exists(path) ? Files.readString(path) : "")
                    .as("%s is out of date. Run ./mvnw test -Dtest=SignOffDocumentTest -Dsign-off.write=true in backend/, "
                            + "check the difference and commit it", path)
                    .isEqualTo(file.getValue());
        }
    }

    @Test
    void everythingTheReleaseGateReportsIsPartOfAnItem() {
        assertThat(document.blockers().stream()
                .filter(blocker -> !document.itemsByKey().containsKey(SignOffDocument.keyOf(blocker))))
                .as("Nobody is asked about these. Add them to an item in src/test/resources/sign-off")
                .isEmpty();
    }

    @Test
    void everyValueOfThisReleaseIsShown() {
        assertThat(document.notShown().stream().filter(path -> !NOT_FOR_REVIEWERS.matcher(path).matches()))
                .as("No reviewer sees these. Show them in an item in src/test/resources/sign-off")
                .isEmpty();
    }

    @Test
    void nothingIsShownThatThisReleaseDoesNotUse() {
        assertThat(document.shownButNotUsed()).isEmpty();
    }
}
