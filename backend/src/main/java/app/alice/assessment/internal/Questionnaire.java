package app.alice.assessment.internal;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import app.alice.assessment.ScoreKey;
import org.jspecify.annotations.Nullable;

/** One file in {@code config/questionnaires}. Its README explains the fields. */
record Questionnaire(String id, String version, String status, String title, String instruction, String recall,
        List<String> evidence, String licence, Scale scale, List<Item> items, List<Score> scores) {

    /** @param text the exact wording, or null while we have no permission to show it */
    record Item(String id, int number, String topic, @Nullable String text, @Nullable String subscale,
            @Nullable Boolean reversed) {

        Item {
            reversed = reversed != null && reversed;
        }

        String shownText() {
            return text != null ? text : topic;
        }
    }

    /** The sum of the items of one subscale, of the listed items, or of all of them. Name and meaning are for the user's data export. */
    record Score(ScoreKey key, String name, String meaning, @Nullable String subscale, @Nullable List<String> items,
            int lowest, int highest) {

        boolean uses(Item item) {
            return (subscale == null || subscale.equals(item.subscale())) && (items == null || items.contains(item.id()));
        }
    }

    /** The exact wording of a licensed questionnaire, from outside the repository. */
    record Wording(@Nullable String instruction, Map<Integer, String> labels, Map<String, String> items) {

        Wording {
            labels = labels == null ? Map.of() : labels;
            items = items == null ? Map.of() : items;
        }

        Stream<String> texts() {
            return Stream.of(Collections.singleton(instruction), labels.values(), items.values()).flatMap(Collection::stream);
        }
    }

    Questionnaire {
        require(!version.isBlank() && !status.isBlank() && !title.isBlank() && !instruction.isBlank() && !recall.isBlank()
                && !licence.isBlank() && evidence != null, id, "a text is missing");
        Set<String> itemIds = items.stream().map(Item::id).collect(Collectors.toSet());
        require(!items.isEmpty() && itemIds.size() == items.size(), id, "an item ID is missing or used twice");
        for (int i = 0; i < items.size(); i++) {
            require(items.get(i).number() == i + 1, id, "the items aren't numbered 1, 2, 3 and so on");
            require(!items.get(i).shownText().isBlank() && !items.get(i).topic().isBlank(), id, "an item has no text");
        }
        long withText = items.stream().filter(item -> item.text() != null).count();
        require(withText == 0 || withText == items.size(), id, "only some items have their exact wording");

        if (scale.type() == Scale.Type.YES_NO) {
            require(items.size() == 1 && scores.isEmpty(), id, "a yes or no question has one item and no score");
        } else {
            require(!scores.isEmpty(), id, "there is no score");
        }
        for (Score score : scores) {
            require(score.items() == null || itemIds.containsAll(new HashSet<>(score.items())), id, "a score uses an unknown item");
            int used = (int) items.stream().filter(score::uses).count();
            require(used > 0 && score.lowest() == used * scale.lowest() && score.highest() == used * scale.highest(), id,
                    "the published range of " + score.key() + " doesn't match its items");
        }
    }

    private static void require(boolean condition, String id, String problem) {
        if (!condition) {
            throw new IllegalArgumentException("Questionnaire " + id + ": " + problem);
        }
    }

    /** Its answer is never stored (D-41). */
    boolean isSafetyQuestion() {
        return scale.type() == Scale.Type.YES_NO;
    }

    /** True while users see our topics instead of the exact wording. */
    boolean draftWording() {
        return items.getFirst().text() == null;
    }

    /** The refusal doesn't repeat the wording, because it ends up in the log. */
    Questionnaire withWording(Wording wording) {
        Set<Integer> answers = scale.options() == null ? Set.of()
                : scale.options().stream().map(Scale.Option::value).collect(Collectors.toSet());
        require(wording.labels().keySet().equals(answers)
                && wording.items().keySet().equals(items.stream().map(Item::id).collect(Collectors.toSet()))
                && wording.texts().noneMatch(text -> text == null || text.isBlank()), id,
                "the texts must cover the instruction, every answer label and every item, and nothing else");
        List<Item> worded = items.stream().map(item -> new Item(item.id(), item.number(), item.topic(),
                wording.items().get(item.id()), item.subscale(), item.reversed())).toList();
        return new Questionnaire(id, version, status, title, wording.instruction(), recall, evidence, licence,
                scale.withLabels(wording.labels()), worded, scores);
    }

    /** True if every answer belongs to an item and is on the scale. Items may be missing. */
    boolean accepts(Map<String, Integer> answers) {
        return answers.values().stream().allMatch(scale::accepts)
                && items.stream().map(Item::id).collect(Collectors.toSet()).containsAll(answers.keySet());
    }

    List<String> missingFrom(Map<String, Integer> answers) {
        return items.stream().map(Item::id).filter(item -> !answers.containsKey(item)).toList();
    }
}
