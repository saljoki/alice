package app.alice.programme.internal;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import app.alice.allocation.Allocation.LifeArea;
import app.alice.assessment.Assessments.DatedScore;
import app.alice.programme.internal.AddOnOffer.Finished;
import org.junit.jupiter.api.Test;

import static app.alice.allocation.Allocation.LifeArea.HEALTH;
import static app.alice.allocation.Allocation.LifeArea.MONEY;
import static app.alice.allocation.Allocation.LifeArea.OTHER;
import static app.alice.allocation.Allocation.LifeArea.WORK;
import static org.assertj.core.api.Assertions.assertThat;

class AddOnOfferTest {

    private static final Instant RATED = Instant.parse("2026-02-01T10:00:00Z");
    private static final Instant BEFORE = RATED.minusSeconds(1);
    private static final Instant AFTER = RATED.plusSeconds(1);

    private final Map<LifeArea, DatedScore> ratings = new EnumMap<>(LifeArea.class);

    @Test
    void onlyRatingsOfSevenOrMoreCount() {
        rate(MONEY, 6);
        assertThat(offer(null, List.of(), null)).isEmpty();
        rate(MONEY, 7);
        assertThat(offer(null, List.of(), null)).containsExactly(MONEY);
        assertThat(AddOnOffer.areas(Map.of(), 7, null, List.of(), null)).isEmpty();
    }

    @Test
    void theHighestIsOfferedAndATieLeavesTheChoice() {
        rate(MONEY, 7);
        rate(WORK, 9);
        rate(HEALTH, 8);
        assertThat(offer(null, List.of(), null)).containsExactly(WORK);
        rate(OTHER, 9);
        assertThat(offer(null, List.of(), null)).containsExactly(WORK, OTHER);
    }

    @Test
    void afterANoTheNextOfferWaitsForANewRating() {
        rate(MONEY, 9);
        assertThat(offer(AFTER, List.of(), null)).isEmpty();
        assertThat(offer(RATED, List.of(), null)).isEmpty();
        assertThat(offer(BEFORE, List.of(), null)).containsExactly(MONEY);
    }

    @Test
    void afterAnAddOnItsAreaCountsOnlyOnceRatedAgain() {
        rate(MONEY, 9);
        rate(WORK, 7);
        assertThat(offer(null, List.of(new Finished(MONEY, AFTER)), null)).containsExactly(WORK);
        assertThat(offer(null, List.of(new Finished(MONEY, BEFORE)), null)).as("repeat it or try another")
                .containsExactly(MONEY, WORK);
        rate(MONEY, 4);
        assertThat(offer(null, List.of(new Finished(MONEY, BEFORE)), null)).containsExactly(WORK);
    }

    @Test
    void aPausedAddOnIsNotOfferedAgain() {
        rate(MONEY, 9);
        rate(WORK, 8);
        assertThat(offer(null, List.of(), MONEY)).containsExactly(WORK);
    }

    private void rate(LifeArea area, int value) {
        ratings.put(area, new DatedScore(value, RATED));
    }

    private List<LifeArea> offer(Instant declinedAt, List<Finished> finished, LifeArea paused) {
        return AddOnOffer.areas(ratings, 7, declinedAt, finished, paused);
    }
}
