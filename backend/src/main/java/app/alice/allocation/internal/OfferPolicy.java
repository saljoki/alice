package app.alice.allocation.internal;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import org.jspecify.annotations.Nullable;

/** When a reassessment is worth an offer (D-53). */
final class OfferPolicy {

    private OfferPolicy() {
    }

    /**
     * @param result     what the rules recommend now
     * @param inForce    the plan the user has. Null if they never answered an offer
     * @param lastAnswer the last offer they answered, or null
     */
    static boolean isDue(PlanChoice result, @Nullable PlanChoice inForce, @Nullable Answered lastAnswer, LocalDate today,
            int waitDaysAfterDecline) {
        if (inForce != null && result.looksLike(inForce)) {
            return false;
        }
        if (lastAnswer == null) {
            return true;
        }
        if (lastAnswer.declinedOfferMadeOn() != null) {
            return ChronoUnit.DAYS.between(lastAnswer.declinedOfferMadeOn(), today) >= waitDaysAfterDecline;
        }
        // They accepted this very recommendation before and then chose something else. Don't ask again.
        return !result.looksLike(lastAnswer.recommended());
    }

    /**
     * @param declinedOfferMadeOn the user's local date, or null if they accepted it. Counting from the offer, not from
     *                            the answer, keeps a slow answer from cancelling the check 28 days later
     */
    record Answered(PlanChoice recommended, @Nullable LocalDate declinedOfferMadeOn) {
    }
}
