package app.alice;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import app.alice.config.Release;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Tools for trying things out locally (M1-11). They live with the tests, so production can't contain them. */
@TestConfiguration(proxyBeanMethods = false)
@Import({LocalTools.TimeTravel.class, SamplePeople.class})
class LocalTools {

    @Bean
    @Primary
    ShiftedClock shiftedClock() {
        return new ShiftedClock();
    }

    /** Switches on what {@code release.yaml} leaves off. */
    @Bean
    @Primary
    @ConditionalOnBooleanProperty("alice.local.offer-programmes")
    Release releaseWithProgrammes() {
        Release release = mock(Release.class);
        when(release.offered()).thenReturn(new Release.Offered(true, true, false));
        return release;
    }

    /** Plain links and forms are enough here, without the token that the web app sends with every save. */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    SecurityFilterChain localToolsSecurity(HttpSecurity http) throws Exception {
        return http.securityMatcher("/local/**").csrf(csrf -> csrf.disable()).build();
    }

    @RestController
    static class TimeTravel {

        private final ShiftedClock clock;

        TimeTravel(ShiftedClock clock) {
            this.clock = clock;
        }

        /** Moves the whole backend forward and answers with its new time. A GET, so that the address bar will do. */
        @GetMapping("/local/time")
        Instant time(@RequestParam(defaultValue = "0") int forwardDays, @RequestParam(defaultValue = "0") int forwardHours) {
            clock.forward(Duration.ofDays(forwardDays).plusHours(forwardHours));
            return clock.instant();
        }
    }

    /** The real time plus a shift. It only moves forward: rows from the future would make no sense. */
    static class ShiftedClock extends Clock {

        private static final ScopedValue<Duration> OWN_SHIFT = ScopedValue.newInstance();

        private volatile Duration shift = Duration.ZERO;

        /** Does something in the past, where time goes on as usual. Meanwhile, everyone else stays in the present. */
        void at(Instant earlier, Runnable something) {
            ScopedValue.where(OWN_SHIFT, Duration.between(Instant.now(), earlier)).run(something);
        }

        synchronized void forward(Duration duration) {
            if (duration.isNegative()) {
                throw new IllegalArgumentException("Time only moves forward");
            }
            shift = shift.plus(duration);
        }

        @Override
        public Instant instant() {
            return Instant.now().plus(OWN_SHIFT.orElse(shift));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }
    }
}
