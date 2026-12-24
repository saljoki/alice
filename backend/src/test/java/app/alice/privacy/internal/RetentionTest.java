package app.alice.privacy.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;
import java.time.Period;

import app.alice.privacy.internal.Retention.Basis;
import app.alice.privacy.internal.Retention.Limits;
import app.alice.privacy.internal.Retention.Schema;
import app.alice.privacy.internal.Retention.Sensitivity;
import app.alice.privacy.internal.Retention.Table;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class RetentionTest {

    @ParameterizedTest
    @CsvSource({
            "P12M, 2027-03-01T03:00:00Z, 2026-03-01T00:00:00Z",
            "P12M, 2028-02-29T23:59:59Z, 2027-02-28T00:00:00Z",
            "P30D, 2026-03-31T00:00:00Z, 2026-03-01T00:00:00Z"})
    void countsBackInWholeUtcDays(Period period, Instant now, Instant expected) {
        assertThat(Retention.ago(period, now)).isEqualTo(expected);
    }

    @Test
    void aMissingOrNegativeLimitStopsTheApplication() {
        assertThatCode(() -> limits(Period.ofDays(30))).doesNotThrowAnyException();
        assertThatIllegalArgumentException().isThrownBy(() -> limits(Period.ZERO));
        assertThatIllegalArgumentException().isThrownBy(() -> limits(Period.ofDays(-1)));
    }

    @Test
    void personalDataNeedsALawfulBasisAndALimit() {
        assertThatIllegalArgumentException().isThrownBy(() -> table("checkin", Sensitivity.HEALTH, Basis.NONE, "P12M"));
        assertThatIllegalArgumentException().isThrownBy(() -> table("checkin", Sensitivity.HEALTH, Basis.EXPLICIT_CONSENT, "unlimited"));
        assertThatIllegalArgumentException().isThrownBy(() -> table("checkin", Sensitivity.HEALTH, Basis.EXPLICIT_CONSENT, "P0D"));
        assertThat(table("checkin", Sensitivity.HEALTH, Basis.EXPLICIT_CONSENT, "P12M").period()).contains(Period.ofMonths(12));
        assertThat(table("account", Sensitivity.PERSONAL, Basis.CONTRACT, "account_life").period()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Checkin", "check in", "a;DROP TABLE account", "a`", ""})
    void onlyPlainTableNamesReachTheSql(String name) {
        assertThatIllegalArgumentException().isThrownBy(() -> table(name, Sensitivity.NONE, Basis.NONE, "unlimited"));
    }

    private static Limits limits(Period notice) {
        return new Limits(Period.ofMonths(24), notice, Period.ofYears(6));
    }

    private static Table table(String name, Sensitivity sensitivity, Basis basis, String keep) {
        return new Table(name, Schema.SERVICE, "Something", sensitivity, basis, keep, "Deleted", null);
    }
}
