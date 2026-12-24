package app.alice.common.internal;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;

import app.alice.common.ErrorSummary;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

/**
 * One line per request: route, status and duration. The route is the pattern, such as {@code /api/checkins/{date}},
 * because a real path holds IDs. No user ID. The request ID is on every line logged while the request is handled.
 *
 * <p>It is the outermost filter, so it also catches what nothing else handled. Tomcat would log the message of such
 * an error, and that can quote what the user sent.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class RequestLog extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLog.class);

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/actuator/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException {
        long start = System.nanoTime();
        String requestId = UUID.randomUUID().toString();
        response.setHeader("X-Request-Id", requestId);
        MDC.put("requestId", requestId);
        try {
            chain.doFilter(request, response);
        } catch (ServletException | RuntimeException e) {
            log.error("Request failed: {}", ErrorSummary.of(e));
            if (!response.isCommitted()) {
                response.sendError(HttpStatus.INTERNAL_SERVER_ERROR.value());
            }
        } finally {
            Object route = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            long milliseconds = Duration.ofNanos(System.nanoTime() - start).toMillis();
            log.atInfo()
                    .addKeyValue("status", response.getStatus())
                    .addKeyValue("durationMs", milliseconds)
                    .log("{} {} {} in {} ms", request.getMethod(), route == null ? "(no route)" : route,
                            response.getStatus(), milliseconds);
            MDC.remove("requestId");
        }
    }
}
