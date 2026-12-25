package app.alice.assessment.internal;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import app.alice.assessment.ScoreKey;
import app.alice.common.PersonalData;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class AssessmentData implements PersonalData {

    static final Set<String> TABLES = Set.of("assessment_progress", "questionnaire_draft", "questionnaire_response",
            "questionnaire_score");

    record Export(@Nullable String lastFinishedSet, @Nullable LocalDate fourWeeksCountedFrom, List<Finished> finished,
            List<Unfinished> unfinished) {
    }

    /** @param answers empty for the safety question, and for answers whose retention period is over */
    record Finished(String questionnaire, String askedAt, Instant completedAt, LocalDate completedOn, List<Answer> answers,
            List<Result> scores) {
    }

    record Unfinished(String questionnaire, Instant startedAt, Instant canBeResumedUntil, List<Answer> answers) {
    }

    record Answer(String question, String answer) {
    }

    record Result(String name, int value, String meaning) {
    }

    private final AssessmentStore store;
    private final Questionnaires questionnaires;

    AssessmentData(AssessmentStore store, Questionnaires questionnaires) {
        this.store = store;
        this.questionnaires = questionnaires;
    }

    @Override
    public Set<String> tables() {
        return TABLES;
    }

    @Override
    public String section() {
        return "questionnaires";
    }

    @Override
    @Transactional(readOnly = true)
    public Export export(UUID userId) {
        List<Finished> finished = store.responses(userId).stream().map(response -> {
            Questionnaire questionnaire = questionnaires.get(response.questionnaire());
            return new Finished(questionnaire.title(), describe(response.occasion()), response.completedAt(),
                    response.completedOn(), answers(questionnaire, response.answers()),
                    results(questionnaire, store.scoresOf(response)));
        }).toList();
        List<Unfinished> unfinished = store.drafts(userId).values().stream().map(draft -> {
            Questionnaire questionnaire = questionnaires.get(draft.questionnaire());
            return new Unfinished(questionnaire.title(), draft.startedAt(), draft.expiresAt(),
                    answers(questionnaire, draft.answers()));
        }).toList();
        Schedule.Progress progress = store.progress(userId);
        return new Export(progress.finished() == null ? null : describe(progress.finished()), progress.clockStartedOn(),
                finished, unfinished);
    }

    private static String describe(int occasion) {
        return switch (occasion) {
            case 0 -> "When you joined";
            case 1 -> "Week 4";
            case 2 -> "Week 8";
            default -> "Monthly";
        };
    }

    private static List<Answer> answers(Questionnaire questionnaire, @Nullable Map<String, Integer> answers) {
        if (answers == null) {
            return List.of();
        }
        return questionnaire.items().stream().filter(item -> answers.containsKey(item.id()))
                .map(item -> new Answer(item.shownText(), questionnaire.scale().describe(answers.get(item.id())))).toList();
    }

    private static List<Result> results(Questionnaire questionnaire, Map<ScoreKey, Integer> scores) {
        return questionnaire.scores().stream().filter(score -> scores.containsKey(score.key()))
                .map(score -> new Result(score.name(), scores.get(score.key()), score.meaning())).toList();
    }

    @Override
    @Transactional
    public void delete(UUID userId) {
        store.deleteAll(userId);
    }
}
