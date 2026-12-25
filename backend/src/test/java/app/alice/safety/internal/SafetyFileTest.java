package app.alice.safety.internal;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import app.alice.safety.Trigger;
import app.alice.safety.internal.SafetyFile.Action;
import app.alice.safety.internal.SafetyFile.ActionType;
import app.alice.safety.internal.SafetyFile.Resource;
import app.alice.safety.internal.SafetyFile.S2;
import app.alice.safety.internal.SafetyFile.S3;
import app.alice.safety.internal.SafetyFile.Triggers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SafetyFileTest {

    private static final Map<Trigger, String> EXPLANATIONS =
            Map.of(Trigger.S1, "a", Trigger.S2, "b", Trigger.S3, "c", Trigger.S4, "d");

    @ParameterizedTest
    @CsvSource({"6, 2, 3, 1", "10, 7, 14, 14", "9, 5, 5, 7"})
    void acceptsS2AtItsBounds(int stress, int needed, int outOf, int again) {
        assertThatCode(() -> new S2(stress, needed, outOf, again)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource({"5, 5, 7, 7", "11, 5, 7, 7", "9, 1, 7, 7", "9, 8, 14, 7", "9, 5, 4, 7", "9, 2, 2, 7", "9, 5, 15, 7",
            "9, 5, 7, 0", "9, 5, 7, 15"})
    void refusesS2OutsideItsBounds(int stress, int needed, int outOf, int again) {
        assertThatThrownBy(() -> new S2(stress, needed, outOf, again)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource({"30, 20, 1, 7", "55, 32, 2, 56"})
    void acceptsS3AtItsBounds(int trait, int stress, int inARow, int days) {
        assertThatCode(() -> new S3(trait, stress, inARow, days)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource({"29, 27, 2, 28", "56, 27, 2, 28", "43, 19, 2, 28", "43, 33, 2, 28", "43, 27, 0, 28", "43, 27, 3, 28",
            "43, 27, 2, 6", "43, 27, 2, 57"})
    void refusesS3OutsideItsBounds(int trait, int stress, int inARow, int days) {
        assertThatThrownBy(() -> new S3(trait, stress, inARow, days)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refusesAListWithoutTheEmergencyNumberOrWithADuplicate() {
        Resource emergency = resource("emergency", "999");

        assertThatCode(() -> file("Hello", List.of(emergency), EXPLANATIONS)).doesNotThrowAnyException();
        assertThatThrownBy(() -> file("Hello", List.of(resource("samaritans", "116123")), EXPLANATIONS))
                .hasMessageContaining("999");
        assertThatThrownBy(() -> file("Hello", List.of(emergency, emergency), EXPLANATIONS)).hasMessageContaining("twice");
        assertThatThrownBy(() -> file(" ", List.of(emergency), EXPLANATIONS)).hasMessageContaining("message");
        assertThatThrownBy(() -> file("Hello", List.of(emergency), Map.of())).hasMessageContaining("explanation");
    }

    @Test
    void refusesAWrongNumberOrAddress() {
        assertThatThrownBy(() -> new Action(ActionType.CALL, "0808 808 8000", "Call", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Action(ActionType.WEB, "http://example.org", "Open", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Action(ActionType.CALL, "116123", "Call", "SHOUT"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void hasNoSwitch() {
        assertThat(Stream.of(SafetyFile.class, Triggers.class, S2.class, S3.class, Resource.class, Action.class)
                .flatMap(type -> Arrays.stream(type.getRecordComponents())).map(RecordComponent::getType))
                .doesNotContain(boolean.class, Boolean.class);
    }

    private static SafetyFile file(String message, List<Resource> resources, Map<Trigger, String> explanations) {
        return new SafetyFile("draft", message, resources, 10, new Triggers(new S2(9, 5, 7, 7), new S3(43, 27, 2, 28)),
                explanations);
    }

    private static Resource resource(String id, String number) {
        return new Resource(id, "Name", "Description", "Hours", new Action(ActionType.CALL, number, "Call", null));
    }
}
