package app.alice.assessment.internal;

import java.time.Instant;

import app.alice.common.Purge;
import org.springframework.stereotype.Component;

/** Removes half-finished questionnaires that can no longer be resumed. */
@Component
class DraftPurge implements Purge {

    private final AssessmentStore store;

    DraftPurge(AssessmentStore store) {
        this.store = store;
    }

    @Override
    public String table() {
        return "questionnaire_draft";
    }

    @Override
    public void purgeBefore(Instant limit) {
        store.deleteDraftsExpiredBefore(limit);
    }
}
