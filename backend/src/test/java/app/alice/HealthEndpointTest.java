package app.alice;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

@BackendTest
class HealthEndpointTest {

    @Autowired
    MockMvcTester mvc;

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness"})
    void reportsUpWithoutDetails(String path) {
        assertThat(mvc.get().uri(path)).hasStatusOk().bodyJson()
                .doesNotHavePath("$.components")
                .extractingPath("$.status").isEqualTo("UP");
    }

    @Test
    void otherActuatorEndpointsAreNotExposed() {
        assertThat(mvc.get().uri("/actuator")).hasStatusOk().bodyJson()
                .extractingPath("$._links").asMap().containsOnlyKeys("self", "health", "health-path");
    }
}
