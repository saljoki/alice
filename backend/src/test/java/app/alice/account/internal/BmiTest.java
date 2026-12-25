package app.alice.account.internal;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class BmiTest {

    @ParameterizedTest
    @CsvSource({
            "175,   70,   22.9",
            "200,   100,  25.0",
            "200,   119.8, 30.0",   // 29.95 rounds up
            "200,   119.7, 29.9",
            "162.5, 58.3, 22.1",
            "100,   400,  400.0",
            "250,   25,   4.0"})
    void isWeightOverHeightSquaredToOneDecimal(BigDecimal heightCm, BigDecimal weightKg, BigDecimal expected) {
        assertThat(Bmi.of(heightCm, weightKg)).isEqualTo(expected);
    }
}
