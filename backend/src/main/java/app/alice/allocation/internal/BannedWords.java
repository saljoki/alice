package app.alice.allocation.internal;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Finds words that no interface text may contain (technical specification 10.2). */
final class BannedWords {

    private final Pattern pattern;

    /** @param words whole words or phrases in any case. A star at the end stands for any ending */
    BannedWords(Collection<List<String>> words) {
        this.pattern = Pattern.compile(words.stream().flatMap(List::stream).map(BannedWords::expression)
                .collect(Collectors.joining("|", "(?<!\\p{L})(?:", ")(?!\\p{L})")),
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    Optional<String> firstIn(String text) {
        // People may type either apostrophe, and a line break in YAML must not hide a phrase.
        String plain = text.replace('\u2019', '\'').replaceAll("\\s+", " ");
        return pattern.matcher(plain).results().map(MatchResult::group).findFirst();
    }

    private static String expression(String word) {
        return word.endsWith("*") ? Pattern.quote(word.substring(0, word.length() - 1)) + "\\p{L}*" : Pattern.quote(word);
    }
}
