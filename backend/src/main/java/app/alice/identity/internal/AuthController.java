package app.alice.identity.internal;

import java.util.Optional;
import java.util.UUID;

import app.alice.common.CurrentUser;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class AuthController {

    record CodeRequest(@NotNull @Size(max = 300) String email) {
    }

    record VerifyRequest(@NotNull @Size(max = 300) String email, @NotNull @Size(max = 20) String code) {
    }

    enum Status {
        SIGNED_IN, NEW
    }

    record VerifyResponse(Status status, @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable String signupToken) {
    }

    record SessionState(boolean signedIn) {
    }

    private final SignIn signIn;
    private final Sessions sessions;
    private final IdentityValues values;

    AuthController(SignIn signIn, Sessions sessions, IdentityValues values) {
        this.signIn = signIn;
        this.sessions = sessions;
        this.values = values;
    }

    @GetMapping("/session")
    SessionState session(@CurrentUser @Nullable UUID userId) {
        return new SessionState(userId != null);
    }

    @PostMapping("/code")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void sendCode(@Valid @RequestBody CodeRequest request, HttpServletRequest http) {
        signIn.sendCode(EmailAddress.of(request.email()), ClientNetwork.of(http.getRemoteAddr()));
    }

    @PostMapping("/verify")
    ResponseEntity<VerifyResponse> verify(@Valid @RequestBody VerifyRequest request, HttpServletRequest http) {
        Optional<String> formerSession = SessionCookie.read(http);
        return switch (signIn.verify(EmailAddress.of(request.email()), request.code(),
                ClientNetwork.of(http.getRemoteAddr()), formerSession)) {
            case SignIn.Known known -> ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE, SessionCookie.set(known.sessionToken(), values.session().absolute()))
                    .body(new VerifyResponse(Status.SIGNED_IN, null));
            case SignIn.New signup -> ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE, SessionCookie.clear())
                    .body(new VerifyResponse(Status.NEW, signup.signupToken()));
        };
    }

    @PostMapping("/sign-out")
    ResponseEntity<Void> signOut(HttpServletRequest http) {
        SessionCookie.read(http).ifPresent(sessions::revoke);
        return signedOut();
    }

    /** For a phone that was lost, or a shared computer that is still signed in. Works for a locked account too. */
    @PostMapping("/sign-out-everywhere")
    ResponseEntity<Void> signOutEverywhere(@CurrentUser @Nullable UUID userId) {
        if (userId != null) {
            sessions.revokeAll(userId);
        }
        return signedOut();
    }

    private static ResponseEntity<Void> signedOut() {
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, SessionCookie.clear()).build();
    }
}
