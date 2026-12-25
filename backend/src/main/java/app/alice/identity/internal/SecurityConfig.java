package app.alice.identity.internal;

import java.util.Optional;
import java.util.UUID;

import app.alice.common.ApiException;
import app.alice.identity.AccountAccess;
import app.alice.identity.AccountAccess.Lock;
import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** Everything under {@code /api} needs a signed-in user whose account isn't locked, unless it is listed here. */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    /** For a page served from the same origin, without inline scripts or styles and without third parties. */
    private static final String CONTENT_SECURITY_POLICY = "default-src 'self'; img-src 'self' data:; object-src 'none'; "
            + "base-uri 'none'; form-action 'self'; frame-ancestors 'none'";

    private static final String PERMISSIONS_POLICY =
            "camera=(), microphone=(), geolocation=(), payment=(), usb=(), browsing-topics=()";

    /** Shared caches may keep these answers and give them to anyone, so they never set a cookie. */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    SecurityFilterChain cacheable(HttpSecurity http) throws Exception {
        return http
                .securityMatcher("/assets/**", "/api/safety/resources")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(SecurityConfig::headers)
                .build();
    }

    @Bean
    SecurityFilterChain api(HttpSecurity http, Sessions sessions, IdentityValues values, AccountAccess access,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) throws Exception {
        // Without this, Spring takes every request for a new sign-in and replaces the CSRF token. A request that is
        // already on its way with the former one would then be refused.
        SecurityContextRepository contexts = new RequestAttributeSecurityContextRepository();
        return http
                .securityContext(context -> context.securityContextRepository(contexts))
                .authorizeHttpRequests(requests -> requests
                        // Without a session nobody knows whose devices to sign out, and the user must hear that.
                        .requestMatchers("/api/auth/sign-out-everywhere").authenticated()
                        .requestMatchers("/actuator/**", "/api/auth/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/account").permitAll()
                        // What a locked account can still do (D-33). Without /api/me the app couldn't tell it is locked.
                        .requestMatchers("/api/consents").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/me", "/api/privacy/export").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/privacy/account-deletion").authenticated()
                        .requestMatchers("/api/**").access(signedInAndOpen(access))
                        .anyRequest().permitAll())
                .csrf(csrf -> csrf.spa().csrfTokenRequestHandler(csrfTokenFromHeader()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new SessionFilter(sessions, values.session().fresh(), contexts), AnonymousAuthenticationFilter.class)
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                        .accessDeniedHandler((request, response, denied) ->
                                errors.resolveException(request, response, null, refusal(denied))))
                .headers(SecurityConfig::headers)
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                .build();
    }

    /**
     * Only the header counts, as no other site can send one. By default Spring takes a form field too. A neighbouring
     * subdomain could then plant the cookie and send a form, and any stranger could make the server read a broken one.
     */
    private static CsrfTokenRequestHandler csrfTokenFromHeader() {
        CsrfTokenRequestAttributeHandler handler = new CsrfTokenRequestAttributeHandler() {
            @Override
            public @Nullable String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken token) {
                return request.getHeader(token.getHeaderName());
            }
        };
        handler.setCsrfRequestAttributeName(null); // sets the cookie at the first request, not only when a page asks for it
        return handler;
    }

    private static void headers(HeadersConfigurer<HttpSecurity> headers) {
        headers.contentSecurityPolicy(policy -> policy.policyDirectives(CONTENT_SECURITY_POLICY))
                .referrerPolicy(policy -> policy.policy(ReferrerPolicy.NO_REFERRER))
                .permissionsPolicyHeader(policy -> policy.policy(PERMISSIONS_POLICY));
    }

    private record Locked(Lock lock) implements AuthorizationResult {

        @Override
        public boolean isGranted() {
            return false;
        }
    }

    private static AuthorizationManager<RequestAuthorizationContext> signedInAndOpen(AccountAccess access) {
        return (user, request) -> {
            if (!(user.get().getPrincipal() instanceof UUID userId)) {
                return new AuthorizationDecision(false);
            }
            Optional<Lock> lock = access.lock(userId);
            return lock.isPresent() ? new Locked(lock.get()) : new AuthorizationDecision(true);
        };
    }

    private static ApiException refusal(AccessDeniedException denied) {
        if (denied instanceof AuthorizationDeniedException refused
                && refused.getAuthorizationResult() instanceof Locked(Lock lock)) {
            return lock == Lock.DELETION
                    ? forbidden("account_locked", "The account is waiting to be deleted")
                    : forbidden("consent_required", "The user has withdrawn a consent that this needs");
        }
        if (denied instanceof CsrfException) {
            return forbidden("invalid_csrf_token", "Copy the XSRF-TOKEN cookie into the X-XSRF-TOKEN header");
        }
        return forbidden("forbidden", "Not allowed");
    }

    private static ApiException forbidden(String code, String message) {
        return new ApiException(HttpStatus.FORBIDDEN, code, message);
    }
}
