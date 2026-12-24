package app.alice.analytics.internal;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import app.alice.analytics.internal.AnalyticsFile.Event;
import app.alice.analytics.internal.AnalyticsFile.Property;
import app.alice.analytics.internal.AnalyticsFile.Type;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventListTest {

    private static final Property RATING = new Property(Type.INTEGER, 1L, 5L, null, null, null);
    private static final Property PILLAR = new Property(Type.CHOICE, null, null, List.of("move", "calm"), null, true);
    private static final Property CODE = new Property(Type.CODE, null, null, null, null, true);
    private static final Property ACTIVITY = new Property(Type.CODE, null, null, null, "[A-Z]{3}-[0-9]{2}", null);

    private final EventList list = new EventList(Map.of(
            "rated", new Event(true, false, Map.of("rating", RATING, "pillar", PILLAR, "version", CODE)),
            "started", new Event(false, true, Map.of("activity_id", ACTIVITY))));

    @Test
    void storesNumbersCodesAndEnumsInOneForm() {
        assertThat(list.fromBackend("rated", Map.of("rating", 5, "pillar", Pillar.CALM, "version", "0.1.0+ab12")))
                .isEqualTo(new EventList.Checked("rated", true, Map.of("rating", 5L, "pillar", "calm", "version", "0.1.0+ab12")));
        assertThat(list.fromBackend("rated", Map.of("rating", 1L, "pillar", "", "version", "")).properties())
                .as("empty means no value").isEqualTo(Map.of("rating", 1L));
    }

    @Test
    void refusesAnUnknownEventOrProperty() {
        assertThatThrownBy(() -> list.fromBackend("rate", Map.of("rating", 5))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> list.fromBackend("rated", Map.of("rating", 5, "comment", "x")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> list.fromBackend("rated", Map.of())).hasMessageContaining("needs rating");
        assertThatThrownBy(() -> list.fromBackend("rated", Map.of("rating", ""))).hasMessageContaining("needs rating");
    }

    @Test
    void refusesValuesOfTheWrongTypeOrOutsideTheRange() {
        for (Object value : Arrays.<Object>asList(0, 6, 4.5, "5", true, List.of(5))) {
            assertThatThrownBy(() -> list.fromBackend("rated", Map.of("rating", value))).as("rating " + value)
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> list.fromBackend("rated", Map.of("rating", 5, "pillar", "other")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"I feel awful", " ", "a\nb", "feeling-low@example.org"})
    void noTextFitsInACodeAndTheRefusalDoesNotRepeatIt(String text) {
        assertThatThrownBy(() -> list.fromBackend("rated", Map.of("rating", 5, "version", text)))
                .hasMessage("rated.version has a value that the event list doesn't allow");
    }

    @Test
    void aClientMaySendOnlyItsOwnEventsWithStrictCodes() {
        assertThat(list.fromClient("started", Map.of("activity_id", "CAL-01")).revealsHealth()).isFalse();
        assertThatThrownBy(() -> list.fromClient("started", Map.of("activity_id", "awful")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> list.fromClient("rated", Map.of("rating", 5))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theFileCannotLetAClientSendAnOpenCodeOrShrinkTheGroupSize() {
        AnalyticsFile.Client client = new AnalyticsFile.Client(14, 5);

        assertThatThrownBy(() -> new AnalyticsFile("draft", client, new AnalyticsFile.Reports(10, List.of()),
                Map.of("opened", new Event(false, true, Map.of("screen", CODE))))).hasMessageContaining("need a pattern");
        assertThatThrownBy(() -> new AnalyticsFile.Reports(9, List.of())).hasMessageContaining("at least 10");
        assertThatThrownBy(() -> new Property(Type.INTEGER, null, null, null, null, null)).hasMessageContaining("minimum");
        assertThatThrownBy(() -> new Property(Type.CHOICE, null, null, List.of(), null, null)).hasMessageContaining("values");
    }

    enum Pillar {
        MOVE, CALM
    }
}
