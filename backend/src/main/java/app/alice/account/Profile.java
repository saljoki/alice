package app.alice.account;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/**
 * Facts from the "About you" step. A field is null until the user has answered it.
 *
 * @param bmi                height and weight are never stored, and this is never shown to the user
 * @param willingToFollowPlan M14, asked only when the Calm Programme is offered
 */
public record Profile(int birthYear, @Nullable Sex sex, @Nullable Integer daysPerWeek, @Nullable Integer minutesPerDay,
        @Nullable Boolean willingToFollowPlan, @Nullable BigDecimal bmi) {

    public enum Sex {
        FEMALE, MALE, INTERSEX, PREFER_NOT_TO_SAY
    }

    /** True when the plan can be built. Sex can be skipped. */
    public boolean hasTimeCommitment() {
        return daysPerWeek != null && minutesPerDay != null;
    }
}
