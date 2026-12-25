package app.alice.common.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.sql.SQLException;

import app.alice.common.ErrorSummary;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

class RequestLogTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Endpoints()).addFilters(new RequestLog()).build();
    private final Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
    private final ListAppender<ILoggingEvent> lines = new ListAppender<>();

    @BeforeEach
    void capture() {
        lines.start();
        root.addAppender(lines);
    }

    @AfterEach
    void release() {
        root.detachAppender(lines);
    }

    @Test
    void logsTheRouteNotThePathWithStatusDurationAndRequestId() throws Exception {
        HttpServletResponse response = mvc.perform(post("/ok/secret-id?mail=secret-query")).andReturn().getResponse();

        ILoggingEvent line = lines.list.getLast();
        assertThat(line.getFormattedMessage()).matches("POST /ok/\\{id} 200 in \\d+ ms");
        assertThat(line.getKeyValuePairs()).extracting(pair -> pair.key).containsExactly("status", "durationMs");
        assertThat(line.getMDCPropertyMap()).containsOnlyKeys("requestId")
                .containsValue(response.getHeader("X-Request-Id"));
        assertThat(MDC.get("requestId")).isNull();
    }

    @Test
    void anUnexpectedErrorIsLoggedWithoutItsMessageAndAnswered500() throws Exception {
        assertThat(mvc.perform(post("/fails/secret-id")).andReturn().getResponse().getStatus()).isEqualTo(500);

        assertThat(lines.list).filteredOn(line -> line.getLevel() == Level.ERROR).singleElement()
                .satisfies(line -> assertThat(line.getFormattedMessage())
                        .contains("DuplicateKeyException", "SQLException (state 23000, code 1062)", "RequestLogTest"));
        assertThat(lines.list).noneSatisfy(line -> assertThat(line.getFormattedMessage()).contains("secret"));
    }

    @Test
    void aCircleOfCausesEnds() {
        RuntimeException first = new RuntimeException("secret");
        first.initCause(new IllegalStateException("secret", first));

        assertThat(ErrorSummary.of(first)).contains("Caused by: java.lang.IllegalStateException").doesNotContain("secret");
    }

    @RestController
    static class Endpoints {

        @PostMapping("/ok/{id}")
        String ok(@PathVariable String id) {
            return "fine";
        }

        @PostMapping("/fails/{id}")
        String fails(@PathVariable String id) {
            throw new DuplicateKeyException("Duplicate entry 'secret@example.com'",
                    new SQLException("Duplicate entry 'secret@example.com'", "23000", 1062));
        }
    }
}
