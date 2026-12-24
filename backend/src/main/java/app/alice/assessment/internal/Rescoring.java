package app.alice.assessment.internal;

import java.util.List;

import app.alice.config.ConfigFiles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Calculates stored scores again from the raw answers, after a scoring key was corrected. Safe to repeat. */
@Component
class Rescoring implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(Rescoring.class);

    private final AssessmentStore store;
    private final Questionnaires questionnaires;
    private final String releaseId;
    private final TransactionTemplate transaction;
    private final List<String> requested;

    Rescoring(AssessmentStore store, Questionnaires questionnaires, ConfigFiles files, TransactionTemplate transaction,
            @Value("${alice.rescore:}") List<String> requested) {
        this.store = store;
        this.questionnaires = questionnaires;
        this.releaseId = files.releaseId();
        this.transaction = transaction;
        this.requested = requested;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        requested.forEach(this::rescore);
    }

    /** All or nothing: an answer that doesn't fit the present items stops it. */
    void rescore(String id) {
        Questionnaire questionnaire = questionnaires.get(id);
        transaction.executeWithoutResult(status -> {
            List<AssessmentStore.Response> responses = store.responsesWithAnswers(id);
            responses.forEach(response -> store.saveScores(response, Scoring.score(questionnaire, response.answers()),
                    questionnaire.version(), releaseId));
            log.info("Scored {} responses to {} again with version {}", responses.size(), id, questionnaire.version());
        });
    }
}
