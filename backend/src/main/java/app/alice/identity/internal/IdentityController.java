package app.alice.identity.internal;

import java.time.Clock;
import java.util.UUID;

import app.alice.common.CurrentUser;
import app.alice.common.SignedIn;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
@RequestMapping("/api/identity")
class IdentityController {

    record MyIdentity(String email) {
    }

    record ChangeRequest(@NotNull @Size(max = 300) String newEmail) {
    }

    record ConfirmRequest(@NotNull @Size(max = 20) String code) {
    }

    private final EmailChanges changes;
    private final IdentityValues values;
    private final Clock clock;

    IdentityController(EmailChanges changes, IdentityValues values, Clock clock) {
        this.changes = changes;
        this.values = values;
        this.clock = clock;
    }

    @GetMapping
    MyIdentity identity(@CurrentUser UUID userId) {
        return new MyIdentity(changes.current(userId).value());
    }

    /** Whoever owns the address owns the account, so an open browser alone must not be enough to change it. */
    @PostMapping("/email-change")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void requestChange(@CurrentUser UUID userId, @Valid @RequestBody ChangeRequest request, HttpServletRequest http) {
        SignedIn.requireFresh(clock);
        changes.sendCode(userId, EmailAddress.of(request.newEmail()), ClientNetwork.of(http.getRemoteAddr()));
    }

    @PostMapping("/email-change/confirm")
    ResponseEntity<MyIdentity> confirmChange(@CurrentUser UUID userId, @Valid @RequestBody ConfirmRequest request,
            HttpServletRequest http) {
        EmailChanges.Changed changed = changes.confirm(userId, request.code(), ClientNetwork.of(http.getRemoteAddr()));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, SessionCookie.set(changed.sessionToken(), values.session().absolute()))
                .body(new MyIdentity(changed.email().value()));
    }
}
