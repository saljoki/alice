package app.alice.allocation.internal;

import java.time.LocalDate;
import java.util.List;

import app.alice.allocation.Allocation.FocusArea;
import app.alice.allocation.Allocation.Pace;
import app.alice.allocation.Allocation.Plan;
import app.alice.allocation.internal.OfferPolicy.Answered;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OfferPolicyTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 3, 1);
    private static final PlanChoice MOVE = flexible(FocusArea.MOVE);
    private static final PlanChoice CALM = flexible(FocusArea.CALM);
    private static final PlanChoice CORE = new PlanChoice(Plan.CORE_ONLY, List.of(FocusArea.MOVE), Pace.STANDARD);

    @Test
    void theFirstResultIsAlwaysOffered() {
        assertThat(OfferPolicy.isDue(MOVE, null, null, TODAY, 28)).isTrue();
    }

    @Test
    void onlyADifferentResultIsOffered() {
        assertThat(OfferPolicy.isDue(MOVE, MOVE, new Answered(MOVE, null), TODAY, 28)).isFalse();
        assertThat(OfferPolicy.isDue(CALM, MOVE, new Answered(MOVE, null), TODAY, 28)).isTrue();
    }

    @Test
    void someoneWhoChangedTheRecommendationIsNotAskedTheSameAgain() {
        assertThat(OfferPolicy.isDue(MOVE, CALM, new Answered(MOVE, null), TODAY, 28)).isFalse();
        assertThat(OfferPolicy.isDue(MOVE, CORE, new Answered(MOVE, null), TODAY, 28)).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"0,false", "27,false", "28,true", "29,true"})
    void waitsAfterADecline(int daysAgo, boolean due) {
        LocalDate madeOn = TODAY.minusDays(daysAgo);
        assertThat(OfferPolicy.isDue(MOVE, CORE, new Answered(MOVE, madeOn), TODAY, 28)).isEqualTo(due);
        assertThat(OfferPolicy.isDue(CALM, MOVE, new Answered(CALM, madeOn), TODAY, 28)).isEqualTo(due);
        assertThat(OfferPolicy.isDue(CALM, CORE, new Answered(MOVE, madeOn), TODAY, 28)).isEqualTo(due);
    }

    @Test
    void aChangeOfPaceOnlyMattersInTheCalmProgramme() {
        assertThat(MOVE.looksLike(new PlanChoice(Plan.FLEXIBLE, List.of(FocusArea.MOVE), Pace.GENTLER))).isTrue();
        assertThat(new PlanChoice(Plan.CALM, List.of(FocusArea.MOVE), Pace.STANDARD)
                .looksLike(new PlanChoice(Plan.CALM, List.of(FocusArea.MOVE), Pace.GENTLER))).isFalse();
    }

    @Test
    void aPlanHasOneOrTwoFocusAreasInAFixedOrder() {
        assertThat(flexible(FocusArea.CALM, FocusArea.MOVE, FocusArea.CALM).focusAreas())
                .containsExactly(FocusArea.MOVE, FocusArea.CALM);
        assertThatThrownBy(OfferPolicyTest::flexible).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> flexible(FocusArea.values())).isInstanceOf(IllegalArgumentException.class);
    }

    private static PlanChoice flexible(FocusArea... areas) {
        return new PlanChoice(Plan.FLEXIBLE, List.of(areas), Pace.STANDARD);
    }
}
