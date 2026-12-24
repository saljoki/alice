package app.alice.assessment.internal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.alice.assessment.ScoreKey;
import app.alice.config.ConfigFiles;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** Every questionnaire, with the licensed wording filled in if this installation has it. */
@Component
class Questionnaires {

    private final Map<String, Questionnaire> byId = new LinkedHashMap<>();

    /** @param textsFile outside the repository, see {@code config/questionnaires/README.md}. Empty for none */
    Questionnaires(ConfigFiles files, @Value("${alice.questionnaire-texts:}") String textsFile) {
        files.loadAll("questionnaires/*.yaml", Questionnaire.class).forEach(each -> byId.put(each.id(), each));
        checkThatEveryScoreComesFromOnePlace();
        if (!textsFile.isBlank()) {
            readTexts(Path.of(textsFile)).forEach((id, wording) -> byId.put(id, get(id).withWording(wording)));
        }
    }

    Questionnaire get(String id) {
        Questionnaire questionnaire = byId.get(id);
        if (questionnaire == null) {
            throw new IllegalArgumentException("No such questionnaire: " + id);
        }
        return questionnaire;
    }

    Set<String> ids() {
        return byId.keySet();
    }

    private void checkThatEveryScoreComesFromOnePlace() {
        List<ScoreKey> keys = byId.values().stream().flatMap(each -> each.scores().stream()).map(Questionnaire.Score::key).toList();
        if (keys.size() != ScoreKey.values().length || !EnumSet.copyOf(keys).equals(EnumSet.allOf(ScoreKey.class))) {
            throw new IllegalArgumentException("Every score must come from exactly one questionnaire, but found " + keys);
        }
    }

    private static Map<String, Questionnaire.Wording> readTexts(Path file) {
        YAMLMapper yaml = YAMLMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
        try (var in = Files.newInputStream(file)) {
            return yaml.readValue(in, new TypeReference<>() {
            });
        } catch (IOException e) {
            throw new UncheckedIOException("Can't read the questionnaire texts", e);
        } catch (JacksonException e) {
            // Its message quotes the file, and the licensed wording must not reach the log.
            throw new IllegalArgumentException("Can't read the questionnaire texts, see line " + e.getLocation().getLineNr());
        }
    }
}
