package app.alice.programme.internal;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import app.alice.account.Accounts;
import app.alice.allocation.Allocation;
import app.alice.allocation.Allocation.LifeArea;
import app.alice.allocation.Allocation.Pace;
import app.alice.allocation.Allocation.Plan;
import app.alice.allocation.Allocations;
import app.alice.allocation.Allocations.PlanChanged;
import app.alice.analytics.Analytics;
import app.alice.assessment.Assessments;
import app.alice.assessment.Assessments.DatedScore;
import app.alice.assessment.ScoreKey;
import app.alice.common.ApiException;
import app.alice.config.ConfigFiles;
import app.alice.config.Release;
import app.alice.plan.Activities;
import app.alice.plan.Activity;
import app.alice.plan.Activity.Pillar;
import app.alice.plan.SessionsElsewhere;
import app.alice.programme.internal.Enrolment.Status;
import app.alice.programme.internal.Programme.Kind;
import app.alice.programme.internal.Programme.Session;
import app.alice.programme.internal.Programme.SessionsPerWeek;
import app.alice.programme.internal.ProgrammeView.ActivitySummary;
import app.alice.programme.internal.ProgrammeView.Offer;
import app.alice.programme.internal.ProgrammeView.OfferedArea;
import app.alice.programme.internal.ProgrammeView.Part;
import app.alice.programme.internal.ProgrammeView.PartType;
import app.alice.programme.internal.ProgrammeView.Programmes;
import app.alice.programme.internal.ProgrammeView.Progress;
import app.alice.programme.internal.ProgrammeView.SessionContent;
import app.alice.programme.internal.ProgrammeView.SessionLine;
import app.alice.programme.internal.ProgrammeView.VersionLine;
import app.alice.programme.internal.ProgrammeView.Week;
import app.alice.programme.internal.Schedule.State;
import app.alice.programme.internal.Variants.Chosen;
import app.alice.programme.internal.Variants.Person;
import app.alice.programme.internal.Variants.Prepared;
import app.alice.programme.internal.Variants.PreparedPart;
import org.jspecify.annotations.Nullable;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ProgrammeService implements SessionsElsewhere {

    private static final Map<LifeArea, ScoreKey> RATINGS = new EnumMap<>(Map.of(
            LifeArea.MONEY, ScoreKey.LIFE_MONEY, LifeArea.WORK, ScoreKey.LIFE_WORK,
            LifeArea.UNCERTAINTY, ScoreKey.LIFE_UNCERTAINTY, LifeArea.HEALTH, ScoreKey.LIFE_HEALTH,
            LifeArea.OTHER, ScoreKey.LIFE_OTHER));

    private final ProgrammeFiles files;
    private final EnrolmentStore store;
    private final Accounts accounts;
    private final Allocations allocations;
    private final Assessments assessments;
    private final Activities activities;
    private final Analytics analytics;
    private final Release release;
    private final String releaseId;
    private final Clock clock;

    ProgrammeService(ProgrammeFiles files, EnrolmentStore store, Accounts accounts, Allocations allocations,
            Assessments assessments, Activities activities, Analytics analytics, Release release, ConfigFiles configFiles,
            Clock clock) {
        this.files = files;
        this.store = store;
        this.accounts = accounts;
        this.allocations = allocations;
        this.assessments = assessments;
        this.activities = activities;
        this.analytics = analytics;
        this.release = release;
        this.releaseId = configFiles.releaseId();
        this.clock = clock;
    }

    @EventListener
    @Transactional
    public void planChanged(PlanChanged change) {
        if (isOffered(Kind.CALM)) {
            calmFollows(change);
        }
        if (isOffered(Kind.ADD_ON)) {
            lock(change.userId(), Kind.ADD_ON).filter(addOn -> !addOn.ended()).ifPresent(addOn -> {
                Pace pace = change.allocation().pace();
                store.update(atPace(addOn, pace, files.programme(addOn.programmeId()).sessionsPerWeek().at(pace)));
            });
        }
    }

    /** The Calm Programme follows the plan: accepting it starts or resumes it, any other plan sets it aside. */
    private void calmFollows(PlanChanged change) {
        Allocation allocation = change.allocation();
        Optional<Enrolment> latest = lock(change.userId(), Kind.CALM);
        if (allocation.plan() != Plan.CALM) {
            latest.filter(calm -> !calm.leftPlan()).ifPresent(calm -> store.update(calm.withLeftPlan(true)));
            return;
        }
        int sessions = files.calm().sessionsPerWeek().nearest(allocation.sessionsPerWeek());
        if (latest.isEmpty() || latest.get().ended() && latest.get().leftPlan()) {
            startCalm(change.userId(), allocation.pace(), sessions, sessions);
            return;
        }
        Enrolment calm = latest.get();
        if (calm.leftPlan()) {
            calm = calm.withLeftPlan(false).with(Status.ACTIVE);
        }
        store.update(atPace(calm, allocation.pace(), sessions));
    }

    /** Only a real change of plan or time replaces another number that the user chose in the programme itself. */
    private static Enrolment atPace(Enrolment enrolment, Pace pace, int sessions) {
        return enrolment.allocatedSessions() == sessions && enrolment.sessionsPerWeek() != sessions ? enrolment
                : enrolment.withSessions(pace, sessions).withAllocated(sessions);
    }

    /** Locking a row that doesn't exist yet could make two requests wait for each other, so this looks first. */
    private Optional<Enrolment> lock(UUID userId, Kind kind) {
        return store.latest(userId, kind).flatMap(found -> store.lockLatest(userId, kind));
    }

    @Transactional(readOnly = true)
    public Programmes overview(UUID userId) {
        if (allocations.current(userId).isEmpty()) {
            return Programmes.NONE;
        }
        Person person = person(userId);
        List<OfferedArea> areas = isOffered(Kind.ADD_ON) ? offeredAreas(userId).stream().map(files::area)
                .map(area -> new OfferedArea(area.area(), area.title(), area.description())).toList() : List.of();
        return new Programmes(progress(userId, Kind.CALM, person), progress(userId, Kind.ADD_ON, person),
                areas.isEmpty() ? null : new Offer(areas));
    }

    /** @param pick the activity the user picked, in a session that offers a choice */
    @Transactional(readOnly = true)
    public SessionContent session(UUID userId, String sessionId, @Nullable String pick) {
        Enrolment enrolment = store.latest(userId, kindOf(sessionId)).orElseThrow(() -> ApiException.notFound("Session"));
        Session session = sessionOf(enrolment, sessionId);
        requireOpen(enrolment, schedule(enrolment).stateOf(sessionId));
        Prepared prepared = prepare(session, person(userId), pick);
        if (pick != null && !prepared.choices().isEmpty()) {
            throw invalidChoice();
        }
        LifeArea area = files.programme(enrolment.programmeId()).area();
        List<Part> parts = prepared.parts().stream().flatMap(part -> part(userId, area, part).stream()).toList();
        List<ActivitySummary> choices = prepared.choices().stream()
                .map(choice -> ActivitySummary.of(choice.activity(), choice.version())).toList();
        return new SessionContent(sessionId, prepared.title(), prepared.minutes(), parts, choices);
    }

    /** @param areaRating 0 to 10, for sessions that ask how much the life area weighs on the user now */
    record Completion(UUID id, int durationSeconds, @Nullable String activityId, @Nullable Integer rating,
            @Nullable Integer areaRating) {
    }

    @Transactional
    public void complete(UUID userId, String sessionId, Completion completion) {
        Enrolment enrolment = store.lockLatest(userId, kindOf(sessionId)).orElseThrow(() -> ApiException.notFound("Session"));
        if (store.hasCompletion(userId, completion.id())) {
            return;
        }
        Session session = sessionOf(enrolment, sessionId);
        requireOpen(enrolment, schedule(enrolment).stateOf(sessionId));
        Prepared prepared = prepare(session, person(userId), completion.activityId());
        if (!prepared.choices().isEmpty()) {
            throw invalidChoice();
        }
        boolean asksRating = prepared.parts().stream().anyMatch(part -> part.areaRating() != null);
        Instant now = clock.instant();
        store.complete(enrolment, completion.id(), sessionId, prepared.title(), prepared.picked(),
                completion.durationSeconds(), completion.rating(),
                asksRating ? completion.areaRating() : null, accounts.today(userId), now);
        analytics.track(userId, "session_completed", Map.of("session_id", sessionId));
        if (!enrolment.ended() && schedule(enrolment).finished()) {
            store.update(enrolment.ended(Status.FINISHED, now));
        }
    }

    record Change(@Nullable Pace pace, @Nullable Integer sessionsPerWeek, @Nullable Status status) {
    }

    @Transactional
    public void change(UUID userId, Kind kind, Change change) {
        requireOffered(kind);
        Enrolment enrolment = store.lockLatest(userId, kind).orElseThrow(() -> ApiException.notFound("Programme"));
        SessionsPerWeek allowed = files.programme(enrolment.programmeId()).sessionsPerWeek();
        Pace pace = change.pace() != null ? change.pace() : enrolment.pace();
        int sessions = change.pace() != null ? allowed.at(pace) : enrolment.sessionsPerWeek();
        if (change.sessionsPerWeek() != null) {
            sessions = change.sessionsPerWeek();
            if (!allowed.allows(sessions)) {
                throw ApiException.invalid("invalid_sessions_per_week", "Choose " + allowed.gentler() + " to " + allowed.standard());
            }
            pace = allowed.paceFor(sessions, pace);
        }
        if (enrolment.leftPlan()) {
            throw ApiException.conflict("not_current_plan", "Choose the Calm Programme as your plan first");
        }
        if (enrolment.ended()) {
            if (kind != Kind.CALM || change.status() != Status.ACTIVE) {
                throw ApiException.conflict("programme_finished", "This programme is finished");
            }
            startCalm(userId, pace, sessions, enrolment.allocatedSessions());
        } else {
            store.update(enrolment.withSessions(pace, sessions)
                    .with(change.status() != null ? change.status() : enrolment.status()));
        }
    }

    @Transactional
    public void startAddOn(UUID userId, LifeArea area) {
        requireOffered(Kind.ADD_ON);
        Programme addOn = files.addOn(area);
        Optional<Enrolment> latest = store.latest(userId, Kind.ADD_ON).filter(one -> !one.ended());
        if (latest.isPresent() && latest.get().programmeId().equals(addOn.id())) {
            return;
        }
        if (latest.isPresent() && latest.get().status() == Status.ACTIVE) {
            throw anotherAddOnRuns();
        }
        if (!offeredAreas(userId).contains(area)) {
            throw ApiException.conflict("not_offered", "This add-on isn't on offer");
        }
        Instant now = clock.instant();
        latest.ifPresent(paused -> store.update(paused.ended(Status.STOPPED, now)));
        Pace pace = allocations.current(userId).orElseThrow().pace();
        int sessions = addOn.sessionsPerWeek().at(pace);
        start(userId, addOn, pace, sessions, sessions, now);
        // Someone may have started another one in a second tab at the same moment.
        if (!store.lockLatest(userId, Kind.ADD_ON).orElseThrow().programmeId().equals(addOn.id())) {
            throw anotherAddOnRuns();
        }
    }

    @Transactional
    public void declineAddOn(UUID userId) {
        requireOffered(Kind.ADD_ON);
        if (!offeredAreas(userId).isEmpty()) {
            store.decline(userId, clock.instant());
        }
    }

    @Override
    public List<Finished> finished(UUID userId, @Nullable Place before, int limit) {
        List<EnrolmentStore.Completed> completed = store.completed(userId, before, limit);
        if (completed.isEmpty()) {
            return List.of();
        }
        Person person = person(userId);
        return completed.stream().map(one -> new Finished(new Place(one.at(), one.id()), one.title(), pillars(one, person), one.on(),
                Math.max(1, Math.round(one.durationSeconds() / 60f)), one.rating())).toList();
    }

    @Override
    public int finishedCount(UUID userId) {
        return store.completedCount(userId);
    }

    @Override
    public Optional<Place> placeOf(UUID userId, UUID id) {
        return store.completedAt(userId, id).map(at -> new Place(at, id));
    }

    /** Calm for a session that a later release no longer has, or for a pick it no longer offers. */
    private List<Pillar> pillars(EnrolmentStore.Completed completed, Person person) {
        List<Pillar> pillars = files.programmeOf(completed.sessionId()).flatMap(programme -> programme.session(completed.sessionId()))
                .stream().flatMap(session -> prepare(session, person, completed.activityId()).parts().stream())
                .filter(part -> part.activity() != null).flatMap(part -> part.activity().activity().pillars().stream())
                .distinct().toList();
        return pillars.isEmpty() ? List.of(Pillar.CALM) : pillars;
    }

    private void startCalm(UUID userId, Pace pace, int sessions, int allocatedSessions) {
        start(userId, files.calm(), pace, sessions, allocatedSessions, clock.instant());
    }

    private void start(UUID userId, Programme programme, Pace pace, int sessions, int allocatedSessions, Instant now) {
        store.start(new Enrolment(UUID.randomUUID(), userId, programme.kind(), programme.id(), Status.ACTIVE, false, pace,
                sessions, allocatedSessions, accounts.today(userId), now, null, releaseId));
    }

    private @Nullable Progress progress(UUID userId, Kind kind, Person person) {
        return isOffered(kind) ? store.latest(userId, kind).map(enrolment -> progress(enrolment, person)).orElse(null) : null;
    }

    private Progress progress(Enrolment enrolment, Person person) {
        Schedule schedule = schedule(enrolment);
        List<Week> weeks = schedule.weeks().stream()
                .map(week -> new Week(week.number(), week.theme(), week.state(), week.opensOn(),
                        week.sessions().stream().map(one -> {
                            Prepared prepared = prepare(one.session(), person, null);
                            return new SessionLine(one.session().id(), prepared.title(), one.session().core(),
                                    prepared.minutes(), one.state());
                        }).toList()))
                .toList();
        return new Progress(enrolment.programmeId(), files.programme(enrolment.programmeId()).title(),
                enrolment.ended() ? ProgrammeView.Status.FINISHED
                        : enrolment.open() ? ProgrammeView.Status.ACTIVE : ProgrammeView.Status.PAUSED,
                enrolment.pace(), enrolment.sessionsPerWeek(), schedule.currentWeek(), weeks);
    }

    private Schedule schedule(Enrolment enrolment) {
        return Schedule.of(files.programme(enrolment.programmeId()).weeksAt(enrolment.sessionsPerWeek()), enrolment.startedOn(),
                store.doneOn(enrolment), accounts.today(enrolment.userId()), enrolment.open());
    }

    private Person person(UUID userId) {
        Allocation allocation = allocations.current(userId).orElseThrow(() -> ApiException.notFound("Plan"));
        boolean healthAddOn = isOffered(Kind.ADD_ON) && store.latest(userId, Kind.ADD_ON)
                .filter(addOn -> !addOn.ended() && files.programme(addOn.programmeId()).area() == LifeArea.HEALTH).isPresent();
        return new Person(allocation, healthAddOn);
    }

    private Prepared prepare(Session session, Person person, @Nullable String pick) {
        return files.variants().prepare(session, person,
                id -> activities.find(id).orElseThrow(() -> new IllegalStateException("Not in the catalogue: " + id)), pick);
    }

    /** Empty while an add-on is active, or when the user declined every plan. */
    private List<LifeArea> offeredAreas(UUID userId) {
        Optional<Enrolment> current = store.latest(userId, Kind.ADD_ON).filter(addOn -> !addOn.ended());
        if (current.filter(addOn -> addOn.status() == Status.ACTIVE).isPresent()
                || allocations.current(userId).filter(allocation -> allocation.plan() != Plan.CORE_ONLY).isEmpty()) {
            return List.of();
        }
        Map<LifeArea, DatedScore> ratings = new EnumMap<>(LifeArea.class);
        RATINGS.keySet().forEach(area -> latestRating(userId, area).ifPresent(rating -> ratings.put(area, rating)));
        List<AddOnOffer.Finished> finished = store.finishedAddOns(userId).stream()
                .map(addOn -> new AddOnOffer.Finished(files.programme(addOn.programmeId()).area(), addOn.startedAt())).toList();
        return AddOnOffer.areas(ratings, files.offerAtRating(), store.declinedAt(userId).orElse(null), finished,
                current.map(addOn -> files.programme(addOn.programmeId()).area()).orElse(null));
    }

    /** Empty for questions that aren't due. */
    private Optional<Part> part(UUID userId, @Nullable LifeArea area, PreparedPart part) {
        if (part.questions() != null) {
            return part.questions().measures().stream()
                    .anyMatch(measure -> isOld(userId, latest(userId, measure), part.questions().afterDays()))
                            ? Optional.of(Part.questions()) : Optional.empty();
        }
        if (part.areaRating() != null) {
            return isOld(userId, latestRating(userId, area), part.areaRating().afterDays())
                    ? Optional.of(Part.areaRating(area)) : Optional.empty();
        }
        return Optional.of(part(part.activity()));
    }

    private boolean isOld(UUID userId, Optional<DatedScore> score, int days) {
        ZoneId zone = accounts.get(userId).timeZone();
        return score.map(one -> !LocalDate.ofInstant(one.completedAt(), zone).plusDays(days).isAfter(accounts.today(userId)))
                .orElse(true);
    }

    /** From the questionnaire or from the add-on itself, whichever is newer. */
    private Optional<DatedScore> latestRating(UUID userId, LifeArea area) {
        return Stream.of(latest(userId, RATINGS.get(area)), store.areaRating(userId, files.addOn(area).id()))
                .flatMap(Optional::stream).max(Comparator.comparing(DatedScore::completedAt));
    }

    private Optional<DatedScore> latest(UUID userId, ScoreKey key) {
        List<DatedScore> history = assessments.history(userId, key);
        return history.isEmpty() ? Optional.empty() : Optional.of(history.getLast());
    }

    private Part part(Chosen chosen) {
        Activity activity = chosen.activity();
        Activity.Version version = chosen.version();
        return new Part(PartType.ACTIVITY, null, ActivitySummary.of(activity, version),
                new VersionLine(version.id(), version.minutes(), version.eyesOpen()), version.steps(), version.prompts(),
                version.rhythm(), null,  // no recordings yet, so no audio URL (D-22)
                activity.pillars().contains(Pillar.MOVE) ? files.variants().exerciseDisclaimer() : null,
                activity.status() == Activity.Status.DRAFT);
    }

    private Kind kindOf(String sessionId) {
        Kind kind = files.programmeOf(sessionId).orElseThrow(() -> ApiException.notFound("Session")).kind();
        requireOffered(kind);
        return kind;
    }

    private Session sessionOf(Enrolment enrolment, String sessionId) {
        return files.programme(enrolment.programmeId()).session(sessionId).orElseThrow(() -> ApiException.notFound("Session"));
    }

    private static void requireOpen(Enrolment enrolment, State state) {
        if (state != State.LOCKED) {
            return;
        }
        if (!enrolment.open()) {
            throw ApiException.conflict("programme_paused", "Resume the programme first");
        }
        throw ApiException.conflict("session_locked", "This session isn't open yet");
    }

    private boolean isOffered(Kind kind) {
        return kind == Kind.CALM ? release.offered().calmProgramme() : release.offered().addOns();
    }

    private void requireOffered(Kind kind) {
        if (!isOffered(kind)) {
            throw ApiException.notFound("Programme");
        }
    }

    private static ApiException invalidChoice() {
        return ApiException.invalid("invalid_choice", "Pick one of the activities this session offers");
    }

    private static ApiException anotherAddOnRuns() {
        return ApiException.conflict("add_on_running", "One add-on at a time");
    }
}
