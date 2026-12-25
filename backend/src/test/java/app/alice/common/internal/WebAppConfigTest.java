package app.alice.common.internal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

import static org.assertj.core.api.Assertions.assertThat;

class WebAppConfigTest {

    @TempDir
    Path folder;

    @BeforeEach
    void buildAWebApp() throws IOException {
        Files.writeString(folder.resolve("index.html"), "index");
        Files.writeString(folder.resolve("sw.js"), "worker");
    }

    @Test
    void servesAFileThatExists() {
        assertThat(resolve("sw.js").getFilename()).isEqualTo("sw.js");
    }

    @ParameterizedTest
    @ValueSource(strings = {"settings", "plan/session/7", "help"})
    void answersAnAppPageWithTheIndex(String path) {
        assertThat(resolve(path).getFilename()).isEqualTo("index.html");
    }

    @ParameterizedTest
    @ValueSource(strings = {"api/unknown", "actuator/env", "assets/old-build.js", "../secret"})
    void leavesEverythingElseMissing(String path) {
        assertThat(resolve(path)).isNull();
    }

    private Resource resolve(String path) {
        var resolver = new WebAppConfig.PageResolver(new FileSystemResource(folder.resolve("index.html")));
        return resolver.resolveResource(null, path, List.of(new FileSystemResource(folder + "/")), null);
    }
}
