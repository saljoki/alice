package app.alice.allocation.internal;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import app.alice.allocation.internal.Decision.StyleLine;
import app.alice.allocation.internal.Decision.WhyLine;
import app.alice.allocation.internal.ToneProfile.Dimension;
import app.alice.allocation.internal.ToneProfile.Style;
import org.jspecify.annotations.Nullable;

/** {@code config/texts.yaml}, checked as a whole: complete, unambiguous and free of banned words. */
final class Texts {

    private final TextsFile file;

    Texts(TextsFile file, BannedWords bannedWords) {
        this.file = file;
        Set<String> ids = new HashSet<>();
        for (Text text : file.texts()) {
            if (!ids.add(text.id())) {
                throw new IllegalArgumentException("Two texts are called " + text.id());
            }
        }
        requireAll(StyleLine.values(), file.style());
        requireAll(WhyLine.values(), file.why());
        all().forEach((id, text) -> check(id, text, bannedWords));
    }

    Map<String, String> inTone(ToneProfile tone) {
        Map<String, String> resolved = new TreeMap<>();
        file.texts().forEach(text -> resolved.put(text.id(), text.inTone(tone)));
        return resolved;
    }

    List<String> style(List<StyleLine> lines) {
        return lines.stream().map(file.style()::get).toList();
    }

    List<String> why(List<WhyLine> lines) {
        return lines.stream().map(file.why()::get).toList();
    }

    /** Every wording in the file by a readable name. */
    Map<String, String> all() {
        Map<String, String> all = new HashMap<>();
        for (Text text : file.texts()) {
            all.put(text.id(), text.neutral());
            text.variants().forEach((style, wording) -> all.put(text.id() + "/" + style, wording));
        }
        file.style().forEach((line, wording) -> all.put("style/" + line, wording));
        file.why().forEach((line, wording) -> all.put("why/" + line, wording));
        return all;
    }

    private static void check(String id, String text, BannedWords bannedWords) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(id + " is empty");
        }
        if (text.contains("{")) {
            throw new IllegalArgumentException(id + " contains a placeholder, which nothing would fill in");
        }
        bannedWords.firstIn(text).ifPresent(word -> {
            throw new IllegalArgumentException("%s contains the banned word \"%s\"".formatted(id, word));
        });
    }

    private static <E extends Enum<E>> void requireAll(E[] lines, Map<E, String> wordings) {
        Arrays.stream(lines).filter(line -> !wordings.containsKey(line)).findFirst().ifPresent(line -> {
            throw new IllegalArgumentException("texts.yaml has no wording for " + line);
        });
    }

    record TextsFile(AllocationConfig.Status status, List<Text> texts, Map<StyleLine, String> style, Map<WhyLine, String> why) {
        TextsFile {
            Objects.requireNonNull(status);
            Objects.requireNonNull(texts);
            Objects.requireNonNull(style);
            Objects.requireNonNull(why);
        }
    }

    /** @param dimension the only dimension the variants differ on (D-56). Null if there are none */
    record Text(String id, String neutral, @Nullable Dimension dimension, Map<Style, String> variants) {
        Text {
            Objects.requireNonNull(id);
            Objects.requireNonNull(neutral, "A text needs a neutral wording");
            variants = variants == null ? Map.of() : variants;
            for (Style style : variants.keySet()) {
                if (style.dimension() != dimension) {
                    throw new IllegalArgumentException("%s varies on %s, so it can't have a variant %s".formatted(id, dimension, style));
                }
            }
        }

        String inTone(ToneProfile tone) {
            Style style = dimension == null ? null : tone.on(dimension);
            return style == null ? neutral : variants.getOrDefault(style, neutral);
        }
    }
}
