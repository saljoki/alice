package app.alice.privacy.internal;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import app.alice.common.CurrentUser;
import app.alice.common.SignedIn;
import app.alice.privacy.internal.DataExport.Export;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/privacy")
class PrivacyController {

    private final DataExport dataExport;
    private final DeletionService deletions;
    private final Clock clock;

    PrivacyController(DataExport dataExport, DeletionService deletions, Clock clock) {
        this.dataExport = dataExport;
        this.deletions = deletions;
        this.clock = clock;
    }

    @GetMapping("/export")
    ResponseEntity<Export> export(@CurrentUser UUID userId) {
        requireFreshSignIn();
        String fileName = "alice-data-" + LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC) + ".json";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fileName).build().toString())
                .body(dataExport.create(userId));
    }

    @PostMapping("/account-deletion")
    ScheduledDeletion delete(@CurrentUser UUID userId, @Valid @RequestBody DeletionRequest request) {
        requireFreshSignIn();
        return new ScheduledDeletion(deletions.request(userId));
    }

    /** Someone who finds an open browser must not be able to take the data or destroy it. */
    private void requireFreshSignIn() {
        SignedIn.requireFresh(clock);
    }

    record DeletionRequest(@AssertTrue boolean confirm) {
    }

    record ScheduledDeletion(LocalDate deletionOn) {
    }
}
