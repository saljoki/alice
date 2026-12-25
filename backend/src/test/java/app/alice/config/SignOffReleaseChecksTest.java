package app.alice.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import app.alice.BackendTest;

/** The release gate also asks the modules, which need the whole application. The rest is in {@link SignOffDocumentTest}. */
@BackendTest
class SignOffReleaseChecksTest {

    @Autowired
    private List<ReleaseCheck> checks;

    @Test
    void whatTheModulesReportIsPartOfAnItemToo() {
        SignOffDocument document = new SignOffDocument(new ConfigFiles());

        assertThat(checks.stream().flatMap(check -> check.blockers().stream())).isNotEmpty().allSatisfy(blocker ->
                assertThat(document.itemsByKey()).containsKey(SignOffDocument.keyOf(blocker)));
    }
}
