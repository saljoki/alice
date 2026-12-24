package app.alice.config;

import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConfigFilesTest {

    private final ConfigFiles files = new ConfigFiles();

    @Test
    void identifiesTheReleaseByVersionAndContent() {
        assertThat(files.releaseId()).matches("\\d+\\.\\d+\\.\\d+\\+[0-9a-f]{12}").isEqualTo(new ConfigFiles().releaseId());
    }

    @Test
    void refusesAFieldItDoesNotKnow() {
        assertThatThrownBy(() -> files.load("release.yaml", OnlyVersion.class)).hasStackTraceContaining("offered");
    }

    @Test
    void readsEveryFile() {
        assertThat(files.loadAll("**/*.yaml", Map.class)).isNotEmpty();
    }

    record OnlyVersion(String version) {
    }
}
