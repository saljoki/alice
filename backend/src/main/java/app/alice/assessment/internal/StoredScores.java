package app.alice.assessment.internal;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import app.alice.assessment.Assessments;
import app.alice.assessment.ScoreKey;
import org.springframework.stereotype.Component;

@Component
class StoredScores implements Assessments {

    private final AssessmentStore store;

    StoredScores(AssessmentStore store) {
        this.store = store;
    }

    @Override
    public Map<ScoreKey, Integer> latestScores(UUID userId) {
        return store.latestScores(userId);
    }

    @Override
    public List<DatedScore> history(UUID userId, ScoreKey key) {
        return store.scores(userId, key);
    }
}
