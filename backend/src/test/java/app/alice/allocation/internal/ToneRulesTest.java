package app.alice.allocation.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import app.alice.allocation.internal.ToneProfile.Dimension;
import app.alice.allocation.internal.ToneProfile.Style;
import app.alice.allocation.internal.ToneRules.Rule;
import app.alice.assessment.ScoreKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static app.alice.assessment.ScoreKey.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ToneRulesTest {

    private static final ToneFile FILE = Person.FILES.load("tone.yaml", ToneFile.class);
    private static final ToneRules RULES = new ToneRules(FILE.rules());

    @ParameterizedTest
    @CsvSource({"CONSCIENTIOUSNESS,9,10,14,15,UNDERSTANDING,STRUCTURED", "EXTRAVERSION,9,10,14,15,QUIET,LIVELY",
            "OPENNESS,9,10,14,15,PRACTICAL,EXPLAINING", "AGREEABLENESS,9,10,14,15,YOU_DECIDE,TOGETHER",
            "AUTONOMY,21,22,34,35,ONE_SUGGESTION,OPTIONS", "ENVIRONMENTAL_MASTERY,21,22,34,35,SMALL_STEPS,WHOLE_WEEK",
            "PERSONAL_GROWTH,21,22,34,35,SMALL_WINS,LEARNING", "POSITIVE_RELATIONS,21,22,34,35,WELCOMING,SHARING",
            "SELF_ACCEPTANCE,21,22,34,35,SELF_KIND,DIRECT_FEEDBACK"})
    void lowAndHighSetAStyleAndTheMiddleIsNeutral(ScoreKey score, int low, int aboveLow, int belowHigh, int high,
            Style lowStyle, Style highStyle) {
        Dimension dimension = lowStyle.dimension();
        assertThat(highStyle.dimension()).isEqualTo(dimension);
        assertThat(tone(Map.of(score, low)).on(dimension)).isEqualTo(lowStyle);
        assertThat(tone(Map.of(score, aboveLow)).on(dimension)).isNull();
        assertThat(tone(Map.of(score, belowHigh)).on(dimension)).isNull();
        assertThat(tone(Map.of(score, high)).on(dimension)).isEqualTo(highStyle);
    }

    @Test
    void rulesWithOneSide() {
        assertThat(tone(Map.of(NEUROTICISM, 14)).on(Dimension.URGENCY)).isNull();
        assertThat(tone(Map.of(NEUROTICISM, 15)).on(Dimension.URGENCY)).isEqualTo(Style.REASSURING);
        assertThat(tone(Map.of(PURPOSE_IN_LIFE, 21)).on(Dimension.MEANING)).isEqualTo(Style.WHAT_MATTERS);
        assertThat(tone(Map.of(PURPOSE_IN_LIFE, 22)).on(Dimension.MEANING)).isNull();
    }

    @Test
    void rulesThatAreOffDoNothing() {
        ToneProfile tone = tone(Map.of(HYPERCOMPETITIVE, 1000, SELF_DEVELOPMENTAL, 1000, PURPOSE_IN_LIFE, 42));
        assertThat(tone.on(Dimension.COMPETITIVE_FRAMING)).isEqualTo(Style.NO_COMPARISON);
        assertThat(tone.on(Dimension.MEANING)).isNull();
        assertThat(FILE.switchedOff()).extracting(Rule::id).containsExactly("T10", "T11", "T23");
    }

    @Test
    void lowPositiveRelationsKeepsInvitationsGentleWhateverExtraversionSays() {
        assertThat(tone(Map.of(EXTRAVERSION, 20, POSITIVE_RELATIONS, 21)).on(Dimension.SOCIAL_FRAMING)).isEqualTo(Style.WELCOMING);
        assertThat(tone(Map.of(EXTRAVERSION, 4, POSITIVE_RELATIONS, 21)).on(Dimension.SOCIAL_FRAMING)).isEqualTo(Style.WELCOMING);
        assertThat(tone(Map.of(EXTRAVERSION, 4, POSITIVE_RELATIONS, 42)).on(Dimension.SOCIAL_FRAMING)).isEqualTo(Style.QUIET);
        assertThat(tone(Map.of(EXTRAVERSION, 20, POSITIVE_RELATIONS, 42)).on(Dimension.SOCIAL_FRAMING)).isEqualTo(Style.LIVELY);
    }

    /** Off in this release, but the override must hold on the day they are switched on. */
    @Test
    void comparisonWinsOverLowSelfAcceptance() {
        List<Rule> all = new ArrayList<>(FILE.rules());
        all.addAll(FILE.switchedOff());
        ToneRules withCompetition = new ToneRules(all);

        ToneProfile both = withCompetition.apply(Map.of(HYPERCOMPETITIVE, 13, SELF_DEVELOPMENTAL, 13, SELF_ACCEPTANCE, 21)).profile();
        assertThat(both.on(Dimension.COMPETITIVE_FRAMING)).isEqualTo(Style.COMPARISON);
        assertThat(both.on(Dimension.EVALUATION)).isEqualTo(Style.SELF_KIND);
        assertThat(withCompetition.apply(Map.of(HYPERCOMPETITIVE, 12, SELF_DEVELOPMENTAL, 13)).profile()
                .on(Dimension.COMPETITIVE_FRAMING)).isEqualTo(Style.PERSONAL_BEST);
        assertThat(withCompetition.apply(Map.of(HYPERCOMPETITIVE, 12, SELF_DEVELOPMENTAL, 12, SELF_ACCEPTANCE, 21)).profile()
                .on(Dimension.COMPETITIVE_FRAMING)).isEqualTo(Style.NO_COMPARISON);
    }

    @Test
    void eachMeasureSetsOnlyItsOwnDimension() {
        ToneRules.Toned toned = RULES.apply(Map.of(CONSCIENTIOUSNESS, 15, NEUROTICISM, 15));
        assertThat(toned.profile().styles()).containsOnly(Map.entry(Dimension.DIRECTNESS, Style.STRUCTURED),
                Map.entry(Dimension.URGENCY, Style.REASSURING), Map.entry(Dimension.COMPETITIVE_FRAMING, Style.NO_COMPARISON));
        assertThat(toned.rules()).containsExactly("T01", "T03", "T12");
    }

    @Test
    void aRuleNeedsExactlyOneLimit() {
        assertThatThrownBy(() -> new Rule("T06", OPENNESS, null, null, Style.EXPLAINING)).hasMessageContaining("T06");
        assertThatThrownBy(() -> new Rule("T06", OPENNESS, 15, 9, Style.EXPLAINING)).hasMessageContaining("T06");
    }

    private static ToneProfile tone(Map<ScoreKey, Integer> scores) {
        return RULES.apply(scores).profile();
    }
}
