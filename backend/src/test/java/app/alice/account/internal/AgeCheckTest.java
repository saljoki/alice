package app.alice.account.internal;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class AgeCheckTest {

    /** In 2026 (D-30): 17 or less never, 19 or more always, exactly 18 only after the birthday. */
    @ParameterizedTest
    @CsvSource({
            "2007,       , true",
            "2007, false , true",
            "2008, true  , true",
            "2008, false , false",
            "2008,       , false",
            "2009, true  , false",
            "2009,       , false",
            "2027, true  , false"})
    void checksTheYearAndAsksOnlyWhereItMatters(int birthYear, @Nullable Boolean turned18, boolean expected) {
        assertThat(AgeCheck.isOldEnough(18, 2026, birthYear, turned18)).isEqualTo(expected);
    }
}
