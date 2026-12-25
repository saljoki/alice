package app.alice.account.internal;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Body mass index: weight in kilograms divided by the square of the height in metres, to one decimal. */
final class Bmi {

    private static final BigDecimal SQUARE_CM_PER_SQUARE_M = BigDecimal.valueOf(10_000);

    private Bmi() {
    }

    static BigDecimal of(BigDecimal heightCm, BigDecimal weightKg) {
        return weightKg.multiply(SQUARE_CM_PER_SQUARE_M).divide(heightCm.multiply(heightCm), 1, RoundingMode.HALF_UP);
    }
}
