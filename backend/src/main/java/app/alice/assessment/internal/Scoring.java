package app.alice.assessment.internal;

import java.util.EnumMap;
import java.util.Map;

import app.alice.assessment.ScoreKey;

/** Turns raw answers into scores. Needs every answer: nothing is estimated (D-42). */
final class Scoring {

    private Scoring() {
    }

    static Map<ScoreKey, Integer> score(Questionnaire questionnaire, Map<String, Integer> answers) {
        if (!questionnaire.accepts(answers) || !questionnaire.missingFrom(answers).isEmpty()) {
            throw new IllegalArgumentException("Can't score incomplete answers to " + questionnaire.id());
        }
        Map<ScoreKey, Integer> scores = new EnumMap<>(ScoreKey.class);
        for (Questionnaire.Score score : questionnaire.scores()) {
            scores.put(score.key(), questionnaire.items().stream()
                    .filter(score::uses)
                    .mapToInt(item -> points(questionnaire.scale(), item, answers.get(item.id())))
                    .sum());
        }
        return scores;
    }

    private static int points(Scale scale, Questionnaire.Item item, int answer) {
        return item.reversed() ? scale.lowest() + scale.highest() - answer : answer;
    }
}
