package app.alice.common;

import java.util.Map;

import app.alice.BackendTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@BackendTest
class JsonFormatTest {

    @Autowired
    JsonMapper json;

    @Test
    void enumsAreLowerSnakeCaseBothWays() {
        assertThat(json.writeValueAsString(new Holder(Example.HEALTH_DATA, Map.of(Example.S1, 1))))
                .isEqualTo("{\"value\":\"health_data\",\"byKey\":{\"s1\":1}}");
        assertThat(json.readValue("{\"value\":\"health_data\",\"byKey\":{\"s1\":1}}", Holder.class).value())
                .isEqualTo(Example.HEALTH_DATA);
    }

    enum Example {
        HEALTH_DATA, S1
    }

    record Holder(Example value, Map<Example, Integer> byKey) {
    }
}
