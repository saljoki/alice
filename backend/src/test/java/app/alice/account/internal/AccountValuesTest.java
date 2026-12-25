package app.alice.account.internal;

import java.util.stream.IntStream;

import app.alice.account.internal.AccountValues.Steps;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class AccountValuesTest {

    @Test
    void onlyFullStepsAreAllowed() {
        Steps minutes = new Steps(15, 120, 15);

        assertThat(IntStream.rangeClosed(-15, 150).filter(minutes::allows)).containsExactly(15, 30, 45, 60, 75, 90, 105, 120);
    }

    @Test
    void theHighestValueMustBeReachable() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Steps(15, 100, 15));
    }

    @Test
    void aLockedAccountNeverWaitsLongerThanPromised() {
        assertThatIllegalArgumentException().isThrownBy(() -> new AccountValues.Deletion(31, 30, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new AccountValues.Deletion(28, 31, 1));
    }
}
