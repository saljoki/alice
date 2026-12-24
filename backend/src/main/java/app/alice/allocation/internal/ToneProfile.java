package app.alice.allocation.internal;

import java.util.EnumMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * The tone that suits one user on each of the eleven dimensions (R18).
 *
 * @param styles a dimension that is absent is neutral (T13)
 */
record ToneProfile(Map<Dimension, Style> styles) {

    static final ToneProfile NEUTRAL = new ToneProfile(Map.of());

    ToneProfile {
        Map<Dimension, Style> copy = new EnumMap<>(Dimension.class);
        copy.putAll(styles);
        styles = copy;
    }

    @Nullable Style on(Dimension dimension) {
        return styles.get(dimension);
    }

    enum Dimension {
        DIRECTNESS, URGENCY, SOCIAL_FRAMING, DETAIL, VOICE, COMPETITIVE_FRAMING, CHOICE, TASK_SIZE, GROWTH_FRAMING,
        MEANING, EVALUATION
    }

    enum Style {
        STRUCTURED(Dimension.DIRECTNESS), UNDERSTANDING(Dimension.DIRECTNESS),
        REASSURING(Dimension.URGENCY),
        LIVELY(Dimension.SOCIAL_FRAMING), QUIET(Dimension.SOCIAL_FRAMING), WELCOMING(Dimension.SOCIAL_FRAMING),
        SHARING(Dimension.SOCIAL_FRAMING),
        EXPLAINING(Dimension.DETAIL), PRACTICAL(Dimension.DETAIL),
        TOGETHER(Dimension.VOICE), YOU_DECIDE(Dimension.VOICE),
        COMPARISON(Dimension.COMPETITIVE_FRAMING), PERSONAL_BEST(Dimension.COMPETITIVE_FRAMING),
        NO_COMPARISON(Dimension.COMPETITIVE_FRAMING),
        ONE_SUGGESTION(Dimension.CHOICE), OPTIONS(Dimension.CHOICE),
        SMALL_STEPS(Dimension.TASK_SIZE), WHOLE_WEEK(Dimension.TASK_SIZE),
        SMALL_WINS(Dimension.GROWTH_FRAMING), LEARNING(Dimension.GROWTH_FRAMING),
        WHAT_MATTERS(Dimension.MEANING), OWN_GOALS(Dimension.MEANING),
        SELF_KIND(Dimension.EVALUATION), DIRECT_FEEDBACK(Dimension.EVALUATION);

        private final Dimension dimension;

        Style(Dimension dimension) {
            this.dimension = dimension;
        }

        Dimension dimension() {
            return dimension;
        }
    }
}
