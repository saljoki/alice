package app.alice.common.internal;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatException;

@ExtendWith(OutputCaptureExtension.class)
class StartupFailureTest {

    @Configuration(proxyBeanMethods = false)
    static class Broken {

        @Bean
        Object gate() {
            throw new IllegalStateException("Release 1.0 isn't ready");
        }
    }

    /** As a message of its own, because the logs of production leave out the messages of errors. */
    @Test
    void theReasonIsInTheLog(CapturedOutput output) {
        SpringApplication application = new SpringApplication(Broken.class);
        application.setWebApplicationType(WebApplicationType.NONE);

        assertThatException().isThrownBy(() -> application.run());

        assertThat(output).contains("APPLICATION FAILED TO START", "Release 1.0 isn't ready");
    }

    @Test
    void otherErrorsKeepTheirMessageToThemselves() {
        assertThat(new StartupFailure().analyze(new RuntimeException(new SQLException("Access denied for 'someone'")))).isNull();
    }
}
