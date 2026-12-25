package app.alice.assessment.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import app.alice.account.Accounts;
import app.alice.analytics.Analytics;
import app.alice.assessment.Assessments.DatedScore;
import app.alice.assessment.Assessments.Occasion;
import app.alice.assessment.Assessments.SetCompleted;
import app.alice.assessment.ScoreKey;
import app.alice.assessment.internal.AssessmentStore.Draft;
import app.alice.assessment.internal.AssessmentStore.Response;
import app.alice.assessment.internal.Schedule.Completion;
import app.alice.assessment.internal.Schedule.Due;
import app.alice.assessment.internal.Schedule.Progress;
import app.alice.common.ApiException;
import app.alice.config.ConfigFiles;
import app.alice.config.Release;
import app.alice.safety.Safety;
import app.alice.safety.SafetyNotice;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Asks, saves, resumes and finishes questionnaires. */
@Service
class AssessmentService {

    record Overview(Optional<Due> due, Map<String, Integer> answered) {
    }

    /** @param draft empty when there is nothing to resume */
    record Opened(Questionnaire questionnaire, Optional<Draft> draft) {
    }

    /** @param expiresAt null when nothing was stored */
    record Saved(int answered, @Nullable Instant expiresAt) {
    }

    record Completed(@Nullable String next, @Nullable SafetyNotice safety, boolean finished) {
    }

    private final AssessmentStore store;
    private final Questionnaires questionnaires;
    private final AssessmentSettings settings;
    private final Schedule schedule;
    private final String releaseId;
    private final Accounts accounts;
    private final Safety safety;
    private final Analytics analytics;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    AssessmentService(AssessmentStore store, Questionnaires questionnaires, ConfigFiles files, Release release,
            Accounts accounts, Safety safety, Analytics analytics, ApplicationEventPublisher events, Clock clock) {
        this.store = store;
        this.questionnaires = questionnaires;
        this.settings = files.load("assessment.yaml", AssessmentSettings.class);
        settings.occasions().values().forEach(entries -> entries.forEach(entry -> questionnaires.get(entry.id())));
        settings.reuseForDays().keySet().forEach(questionnaires::get);
        this.schedule = new Schedule(settings, release.offered());
        this.releaseId = files.releaseId();
        this.accounts = accounts;
        this.safety = safety;
        this.analytics = analytics;
        this.events = events;
        this.clock = clock;
    }

    /** Where one user stands at this moment. */
    private record Situation(LocalDate today, Progress progress, Map<String, Response> latest, Optional<Due> due) {
    }

    /** Every questionnaire of this release, whenever it is asked. */
    List<Questionnaire> asked() {
        return questionnaires.ids().stream().filter(schedule::everAsks).map(questionnaires::get).toList();
    }

    @Transactional(readOnly = true)
    Overview overview(UUID userId) {
        Optional<Due> due = situation(userId).due();
        Map<String, Integer> answered = new HashMap<>();
        if (due.isPresent()) {
            store.drafts(userId).values().stream().filter(this::canResume)
                    .forEach(draft -> answered.put(draft.questionnaire(), draft.answers().size()));
            due.get().steps().stream().filter(Schedule.Step::done)
                    .forEach(step -> answered.put(step.questionnaire(), questionnaires.get(step.questionnaire()).items().size()));
        }
        return new Overview(due, answered);
    }

    @Transactional(readOnly = true)
    Opened open(UUID userId, String id) {
        return new Opened(asked(id), draft(userId, id));
    }

    /** Adds to what was saved before. Late or repeated saves of a finished questionnaire change nothing. */
    @Transactional
    Saved save(UUID userId, String id, Map<String, Integer> answers) {
        Questionnaire questionnaire = accepting(id, answers);
        store.lock(userId);
        Situation now = situation(userId);
        if (!isDue(now, id)) {
            if (now.latest().containsKey(id)) {
                return new Saved(questionnaire.items().size(), null);
            }
            throw notDue(id);
        }
        if (questionnaire.isSafetyQuestion()) {
            return new Saved(0, null);
        }
        Instant savedAt = now();
        Draft draft = draft(userId, id).orElseGet(() -> new Draft(id, questionnaire.version(), Map.of(), savedAt,
                savedAt.plus(Duration.ofHours(settings.resumeWithinHours()))));
        Draft merged = new Draft(id, draft.version(), merge(draft, answers), draft.startedAt(), draft.expiresAt());
        store.saveDraft(userId, merged);
        return new Saved(merged.answers().size(), merged.expiresAt());
    }

    /** Records a Yes to the safety question. Null for everything else. Call it before {@link #complete}. */
    @Transactional
    @Nullable SafetyNotice recordYes(UUID userId, String id, Map<String, Integer> answers) {
        if (!saidYes(accepting(id, answers), answers)) {
            return null;
        }
        Situation now = situation(userId);
        Response last = now.latest().get(id);
        // The day tells one answer from the next. A finished one that is repeated keeps its day, also after midnight.
        LocalDate day = last == null || isDue(now, id) ? now.today() : last.completedOn();
        return safety.safetyQuestionAnsweredYes(userId, id + ":" + day);
    }

    /**
     * Scores the questionnaire. Repeating the request gives the same reply and stores nothing more. A refusal keeps the
     * lock row: taking it back would make requests that wait for it deadlock.
     */
    @Transactional(noRollbackFor = UnansweredException.class)
    Completed complete(UUID userId, String id, Map<String, Integer> answers, @Nullable SafetyNotice afterYes) {
        Questionnaire questionnaire = accepting(id, answers);
        store.lock(userId);
        Situation before = situation(userId);
        if (!isDue(before, id)) {
            return repeated(userId, before, questionnaire, afterYes);
        }
        Optional<Draft> draft = draft(userId, id);
        Map<String, Integer> all = draft.map(saved -> merge(saved, answers)).orElse(answers);
        List<String> missing = questionnaire.missingFrom(all);
        if (!missing.isEmpty()) {
            throw new UnansweredException(missing);
        }

        Due due = before.due().orElseThrow();
        Instant completedAt = now();
        SafetyNotice notice;
        if (questionnaire.isSafetyQuestion()) {
            notice = afterYes;
            store.saveResponse(new Response(UUID.randomUUID(), userId, id, questionnaire.version(), releaseId, due.number(),
                    completedAt, before.today(), null));
        } else {
            Map<ScoreKey, Integer> scores = Scoring.score(questionnaire, all);
            Response response = new Response(UUID.randomUUID(), userId, id, questionnaire.version(), releaseId, due.number(),
                    completedAt, before.today(), all);
            store.saveResponse(response);
            store.saveScores(response, scores, questionnaire.version(), releaseId);
            store.deleteDraft(userId, id);
            notice = highScoreNotice(response, scores);
        }
        track(userId, id, draft, completedAt);

        Map<String, Completion> latest = completions(before.latest());
        latest.put(id, new Completion(due.number(), before.today()));
        Optional<String> next = schedule.occasion(due.number(), latest, before.today()).next();
        if (next.isEmpty()) {
            finish(userId, due, before.progress(), latest);
        }
        return new Completed(next.orElse(null), notice, next.isEmpty());
    }

    private void finish(UUID userId, Due due, Progress progress, Map<String, Completion> latest) {
        LocalDate clockStartedOn = due.occasion() == Occasion.ONBOARDING ? latest.get(AssessmentSettings.PSS10).on()
                : progress.clockStartedOn();
        store.saveProgress(userId, new Progress(clockStartedOn, due.number()));
        if (due.occasion() == Occasion.ONBOARDING) {
            analytics.track(userId, "onboarding_completed",
                    Map.of("duration_s", Duration.between(accounts.get(userId).createdAt(), clock.instant()).toSeconds()));
        }
        events.publishEvent(new SetCompleted(userId, due.occasion()));
    }

    /**
     * The first reply may have been lost, so the safety notice has to be given again. {@link Safety} records the same
     * cause only once. A No that became a Yes, after going back in the browser, still counts.
     */
    private Completed repeated(UUID userId, Situation now, Questionnaire questionnaire, @Nullable SafetyNotice afterYes) {
        Response earlier = now.latest().get(questionnaire.id());
        if (earlier == null) {
            throw notDue(questionnaire.id());
        }
        SafetyNotice notice = afterYes == null ? highScoreNotice(earlier, store.scoresOf(earlier)) : afterYes;
        return new Completed(now.due().flatMap(Due::next).orElse(null), notice, now.due().isEmpty());
    }

    /** S3. Call it once the scores are stored. */
    private @Nullable SafetyNotice highScoreNotice(Response response, Map<ScoreKey, Integer> scores) {
        UUID userId = response.userId();
        Optional<SafetyNotice> notice = Optional.empty();
        if (scores.containsKey(ScoreKey.STICSA_TRAIT)) {
            notice = safety.afterTraitAnxiety(userId, response.id(), scores.get(ScoreKey.STICSA_TRAIT));
        } else if (scores.containsKey(ScoreKey.PSS10)) {
            notice = safety.afterPerceivedStress(userId, response.id(),
                    store.history(userId, ScoreKey.PSS10).stream().map(DatedScore::value).toList().reversed());
        }
        return notice.orElse(null);
    }

    private void track(UUID userId, String id, Optional<Draft> draft, Instant completedAt) {
        Map<String, Object> properties = new HashMap<>(Map.of("instrument_id", id));
        // Unknown when all answers came at once.
        draft.ifPresent(saved -> properties.put("duration_s", Duration.between(saved.startedAt(), completedAt).toSeconds()));
        analytics.track(userId, "measure_completed", properties);
    }

    private Situation situation(UUID userId) {
        LocalDate today = accounts.today(userId);
        Progress progress = store.progress(userId);
        Map<String, Response> latest = store.latestResponses(userId);
        return new Situation(today, progress, latest, schedule.due(progress, completions(latest), today));
    }

    private static Map<String, Completion> completions(Map<String, Response> latest) {
        return latest.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                entry -> new Completion(entry.getValue().occasion(), entry.getValue().completedOn())));
    }

    private static boolean isDue(Situation situation, String id) {
        return situation.due().filter(due -> due.asks(id)).isPresent();
    }

    private Questionnaire asked(String id) {
        if (!schedule.everAsks(id)) {
            throw ApiException.notFound("Questionnaire");
        }
        return questionnaires.get(id);
    }

    private Questionnaire accepting(String id, Map<String, Integer> answers) {
        Questionnaire questionnaire = asked(id);
        if (!questionnaire.accepts(answers)) {
            throw ApiException.invalid("invalid_answers", "An answer has an unknown item or isn't on the scale");
        }
        return questionnaire;
    }

    private Optional<Draft> draft(UUID userId, String id) {
        return Optional.ofNullable(store.drafts(userId).get(id)).filter(this::canResume);
    }

    private boolean canResume(Draft draft) {
        return clock.instant().isBefore(draft.expiresAt())
                && draft.version().equals(questionnaires.get(draft.questionnaire()).version());
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static boolean saidYes(Questionnaire questionnaire, Map<String, Integer> answers) {
        return questionnaire.isSafetyQuestion() && answers.containsValue(1);
    }

    private static Map<String, Integer> merge(Draft draft, Map<String, Integer> answers) {
        Map<String, Integer> merged = new HashMap<>(draft.answers());
        merged.putAll(answers);
        return merged;
    }

    private static ApiException notDue(String id) {
        return ApiException.conflict("not_due", id + " isn't asked at the moment");
    }
}
