package app.alice.assessment.internal;

import java.time.Instant;

import app.alice.common.Purge;
import org.springframework.stereotype.Component;

/** Removes the raw answers and keeps the scores, and the fact that the questionnaire was answered. */
@Component
class AnswerPurge implements Purge {

    private final AssessmentStore store;

    AnswerPurge(AssessmentStore store) {
        this.store = store;
    }

    @Override
    public String table() {
        return "questionnaire_response";
    }

    @Override
    public void purgeBefore(Instant limit) {
        store.forgetAnswersBefore(limit);
    }
}
