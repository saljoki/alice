package app.alice.identity.internal;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

import app.alice.common.SignedIn;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

/** Turns the session cookie into the current user, whose name is the internal user ID. */
class SessionFilter extends OncePerRequestFilter {

    private final Sessions sessions;
    private final Duration fresh;
    private final SecurityContextRepository contexts;

    SessionFilter(Sessions sessions, Duration fresh, SecurityContextRepository contexts) {
        this.sessions = sessions;
        this.fresh = fresh;
        this.contexts = contexts;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(request.getContextPath() + "/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        SessionCookie.read(request).flatMap(sessions::use).ifPresent(session -> {
            var user = UsernamePasswordAuthenticationToken.authenticated(session.userId(), null, List.of());
            user.setDetails(new SignedIn(session.authenticatedAt().plus(fresh)));
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(user);
            SecurityContextHolder.setContext(context);
            contexts.saveContext(context, request, response);
        });
        chain.doFilter(request, response);
    }
}
