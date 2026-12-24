package app.alice.allocation.internal;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import app.alice.allocation.internal.ToneProfile.Dimension;
import app.alice.allocation.internal.ToneProfile.Style;
import app.alice.assessment.ScoreKey;
import org.jspecify.annotations.Nullable;

/** R18: turns scores into a tone. The limits are in {@code config/tone.yaml}, the overrides are here. */
final class ToneRules {

    /**
     * Where several styles of one dimension apply, the first one here wins.
     * <ul>
     * <li>Low Positive Relations keeps invitations gentle, whatever the Extraversion rules say (T20). Quiet comes before
     * sharing, so that nobody who likes quiet is asked to share.
     * <li>Comparison wins over personal best. The specification leaves this open.
     * </ul>
     */
    private static final List<Style> PRECEDENCE = List.of(Style.WELCOMING, Style.QUIET, Style.LIVELY, Style.SHARING,
            Style.COMPARISON, Style.PERSONAL_BEST);

    private final List<Rule> rules;

    ToneRules(List<Rule> rules) {
        this.rules = List.copyOf(rules);
    }

    Toned apply(Map<ScoreKey, Integer> scores) {
        List<Rule> met = rules.stream().filter(rule -> rule.isMetBy(scores.get(rule.score()))).toList();
        Set<Style> candidates = EnumSet.noneOf(Style.class);
        met.forEach(rule -> candidates.add(rule.style()));

        Map<Dimension, Style> styles = new EnumMap<>(Dimension.class);
        Stream.concat(PRECEDENCE.stream().filter(candidates::contains), candidates.stream())
                .forEach(style -> styles.putIfAbsent(style.dimension(), style));

        List<String> applied = new ArrayList<>(met.stream().map(Rule::id).toList());
        // T12. It also covers low Self-acceptance (T24), which rules out comparison unless T10 applies. T10 then wins.
        // T03 needs no code to override urgency: no other rule sets that dimension, and no text may be urgent (D-56).
        if (styles.putIfAbsent(Dimension.COMPETITIVE_FRAMING, Style.NO_COMPARISON) == null) {
            applied.add("T12");
        }
        return new Toned(new ToneProfile(styles), applied);
    }

    record Toned(ToneProfile profile, List<String> rules) {
    }

    /** Exactly one limit, both inclusive. */
    record Rule(String id, ScoreKey score, @Nullable Integer atLeast, @Nullable Integer atMost, Style style) {

        Rule {
            if (!Objects.requireNonNull(id).matches("T\\d\\d")) {
                throw new IllegalArgumentException("Not a tone rule ID: " + id);
            }
            Objects.requireNonNull(score);
            Objects.requireNonNull(style);
            if ((atLeast == null) == (atMost == null)) {
                throw new IllegalArgumentException(id + " needs either atLeast or atMost");
            }
        }

        boolean isMetBy(@Nullable Integer value) {
            return value != null && (atLeast != null ? value >= atLeast : value <= Objects.requireNonNull(atMost));
        }
    }
}
