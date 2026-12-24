package app.alice.assessment.internal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import app.alice.assessment.ScoreKey;
import app.alice.assessment.internal.Questionnaire.Item;
import app.alice.assessment.internal.Questionnaire.Score;
import org.assertj.core.util.Throwables;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuestionnairesTest {

    @TempDir
    Path folder;

    @Test
    void onlyFreeWordingIsInTheRepository() {
        assertThat(RealConfig.QUESTIONNAIRES.ids()).filteredOn(id -> !RealConfig.QUESTIONNAIRES.get(id).draftWording())
                .containsExactlyInAnyOrder("mini_ipip", "fitness", "life_areas", "safety_question");
    }

    @Test
    void theWordingComesFromAFileOutsideTheRepository() throws IOException {
        Questionnaires worded = read("""
                loneliness:
                  instruction: The given instruction
                  labels: {1: Low, 2: Middle, 3: High}
                  items: {q1: First text, q2: Second text, q3: Third text}
                """);
        Questionnaire loneliness = worded.get("loneliness");

        assertThat(loneliness.draftWording()).isFalse();
        assertThat(loneliness.instruction()).isEqualTo("The given instruction");
        assertThat(loneliness.scale().options()).containsExactly(new Scale.Option(1, "Low"), new Scale.Option(2, "Middle"),
                new Scale.Option(3, "High"));
        assertThat(loneliness.items()).extracting(Item::shownText).containsExactly("First text", "Second text", "Third text");
        assertThat(worded.get("pss10").draftWording()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "loneliness: {instruction: SECRET, labels: {1: SECRET, 2: SECRET, 3: SECRET}, items: {q1: SECRET, q2: SECRET}}",
            "loneliness: {instruction: SECRET, labels: {1: SECRET, 2: SECRET, 3: SECRET}, items: {q1: SECRET, q2: SECRET, q3: ' '}}",
            "loneliness: {instruction: SECRET, labels: {1: SECRET, 2: SECRET, 3: SECRET}, items: {q1: SECRET, q2: SECRET, q3: }}",
            "loneliness: {instruction: SECRET, labels: {1: SECRET, 2: SECRET, 3: SECRET}, items: {q1: SECRET, q2: SECRET, q3: SECRET, q4: SECRET}}",
            "loneliness: {instruction: SECRET, labels: {1: SECRET, 3: SECRET}, items: {q1: SECRET, q2: SECRET, q3: SECRET}}",
            "loneliness: {instruction: SECRET, items: {q1: SECRET, q2: SECRET, q3: SECRET}}",
            "loneliness: {labels: {1: SECRET, 2: SECRET, 3: SECRET}, items: {q1: SECRET, q2: SECRET, q3: SECRET}}",
            "loneliness: {instruction: SECRET}",
            "loneliness: {q1: SECRET}",
            "unknown: {instruction: SECRET}",
            "loneliness: {instruction: SECRET: SECRET}",
            "loneliness:\n  instruction: SECRET: SECRET\n"})
    void incompleteOrUnknownTextsStopTheStartWithoutRepeatingThem(String texts) {
        assertThatThrownBy(() -> read(texts)).isInstanceOf(IllegalArgumentException.class)
                .satisfies(refusal -> assertThat(Throwables.getStackTrace(refusal)).doesNotContain("SECRET"));
    }

    @Test
    void aMissingTextsFileStopsTheStart() {
        assertThatThrownBy(() -> new Questionnaires(RealConfig.FILES, folder.resolve("missing.yaml").toString()))
                .hasMessageContaining("Can't read the questionnaire texts");
    }

    @Test
    void aRangeThatDoesNotFitTheItemsIsRefused() {
        assertThat(oneItem(score(0, 10, null, null)).scores()).hasSize(1);
        assertThatThrownBy(() -> oneItem(score(0, 11, null, null))).hasMessageContaining("range");
        assertThatThrownBy(() -> oneItem(score(0, 10, "other", null))).hasMessageContaining("range");
        assertThatThrownBy(() -> oneItem(score(0, 10, null, List.of("q1", "q2")))).hasMessageContaining("unknown item");
    }

    @Test
    void aGapInTheAnswersIsRefusedBecauseItBreaksReversing() {
        assertThatThrownBy(() -> new Scale(Scale.Type.CHOICE, List.of(new Scale.Option(1, "a"), new Scale.Option(3, "b")),
                null, null, null, null)).isInstanceOf(IllegalArgumentException.class);
    }

    private Questionnaires read(String texts) throws IOException {
        Path file = Files.writeString(folder.resolve("texts.yaml"), texts);
        return new Questionnaires(RealConfig.FILES, file.toString());
    }

    private static Score score(int lowest, int highest, String subscale, List<String> items) {
        return new Score(ScoreKey.LIFE_MONEY, "Name", "Meaning", subscale, items, lowest, highest);
    }

    private static Questionnaire oneItem(Score score) {
        return new Questionnaire("test", "1", "draft", "Title", "Instruction", "Recall", List.of(), "Licence",
                new Scale(Scale.Type.SLIDER, null, 0, 10, "None", "A lot"),
                List.of(new Item("q1", 1, "Topic", null, null, null)), List.of(score));
    }
}
