package app.alice.config;

import java.util.Collection;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConfigFilesTest {

    private static final Pattern STRAIGHT = Pattern.compile("\\p{L}'\\p{L}|\\p{L}s' |\"");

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

    /**
     * Spring also looks for its own settings in a folder named config. A file with this name would count for more than
     * {@code application.yaml}, and one line in it could switch the release gate off.
     */
    @Test
    void holdsNoSettingsOfTheApplication() {
        assertThat(files.trees().keySet()).isNotEmpty().noneMatch(name -> name.startsWith("application"));
    }

    /** What people read has curly apostrophes and quotation marks everywhere, like the texts of the web app. */
    @Test
    void writesApostrophesAndQuotationMarksTheSameWayEverywhere() {
        assertThat(files.loadAll("**/*.yaml", Map.class).stream().flatMap(ConfigFilesTest::texts))
                .noneMatch(text -> STRAIGHT.matcher(text).find());
    }

    private static Stream<String> texts(Object value) {
        return switch (value) {
            // The banned words of tone.yaml are patterns, which find both kinds.
            case Map<?, ?> map -> map.entrySet().stream().filter(entry -> !entry.getKey().equals("bannedWords"))
                    .flatMap(entry -> texts(entry.getValue()));
            case Collection<?> list -> list.stream().flatMap(ConfigFilesTest::texts);
            case String text -> Stream.of(text);
            case null, default -> Stream.empty();
        };
    }

    record OnlyVersion(String version) {
    }
}
