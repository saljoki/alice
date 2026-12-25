package app.alice.plan.internal;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import app.alice.account.Accounts;
import app.alice.account.Accounts.Account;
import app.alice.account.Profile;
import app.alice.allocation.Allocation;
import app.alice.allocation.Allocations;
import app.alice.analytics.Analytics;
import app.alice.checkin.Checkins;
import app.alice.common.ApiException;
import app.alice.common.Uuids;
import app.alice.config.ConfigFiles;
import app.alice.plan.Activity;
import app.alice.plan.Activity.OfferedIn;
import app.alice.plan.Activity.Pillar;
import app.alice.plan.Activity.Status;
import app.alice.plan.Activity.Version;
import app.alice.plan.SessionsElsewhere;
import app.alice.plan.SessionsElsewhere.Finished;
import app.alice.plan.SessionsElsewhere.Place;
import app.alice.plan.internal.PlanStore.PastSlot;
import app.alice.plan.internal.PlanStore.Session;
import app.alice.plan.internal.PlanStore.Slot;
import app.alice.plan.internal.PlanStore.SlotStatus;
import app.alice.plan.internal.PlanStore.Week;
import app.alice.plan.internal.PlanViews.ActivitySession;
import app.alice.plan.internal.PlanViews.ActivitySummary;
import app.alice.plan.internal.PlanViews.HistoryItem;
import app.alice.plan.internal.PlanViews.SlotView;
import app.alice.plan.internal.PlanViews.VersionView;
import app.alice.plan.internal.PlanViews.WeekStatus;
import app.alice.plan.internal.PlanViews.WeekView;
import app.alice.plan.internal.WeekGenerator.Choice;
import app.alice.plan.internal.WeekGenerator.Reason;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * The Flexible Plan of one user: this week's activities and what the user does with them.
 *
 * <p>A request that had to wait for the lock must see what the other one wrote, hence {@code READ_COMMITTED}.
 */
@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
class PlanService {

    /** The order of the database, which compares IDs as unsigned bytes. */
    private static final Comparator<Finished> NEWEST_FIRST = Comparator.comparing((Finished one) -> one.place().at())
            .thenComparing(one -> Uuids.toBytes(one.place().id()), Arrays::compareUnsigned).reversed();

    private final PlanStore store;
    private final WeekGenerator generator;
    private final PlanConfig config;
    private final Catalogue catalogue;
    private final Allocations allocations;
    private final Accounts accounts;
    private final Checkins checkins;
    private final SessionsElsewhere elsewhere;
    private final Analytics analytics;
    private final ConfigFiles files;
    private final Clock clock;

    PlanService(PlanStore store, WeekGenerator generator, PlanConfig config, Catalogue catalogue, Allocations allocations,
            Accounts accounts, Checkins checkins, SessionsElsewhere elsewhere, Analytics analytics, ConfigFiles files, Clock clock) {
        this.store = store;
        this.generator = generator;
        this.config = config;
        this.catalogue = catalogue;
        this.allocations = allocations;
        this.accounts = accounts;
        this.checkins = checkins;
        this.elsewhere = elsewhere;
        this.analytics = analytics;
        this.files = files;
        this.clock = clock;
    }

    /**
     * Starts or changes the plan as soon as the user has accepted it. Runs after that transaction, so a failure here
     * can't undo the acceptance. The next time the user opens the week, {@link #week} catches up.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    void planChanged(Allocations.PlanChanged event) {
        currentWeek(event.userId());
    }

    WeekView week(UUID userId) {
        return currentWeek(userId).map(week -> view(userId, week)).orElse(WeekView.NONE);
    }

    List<ActivitySummary> alternatives(UUID userId, UUID slotId) {
        Slot slot = changeableSlot(userId, slotId);
        Allocation allocation = flexiblePlan(userId).orElseThrow();
        int minutesPerDay = time(userId, allocation).minutesPerDay();
        return alternatives(userId, slot, allocation).stream()
                .map(activity -> ActivitySummary.of(activity,
                        VersionChoice.choose(activity, allocation, minutesPerDay, config.length())))
                .toList();
    }

    WeekView swap(UUID userId, UUID slotId, String activityId) {
        Slot slot = changeableSlot(userId, slotId);
        if (slot.activityId().equals(activityId)) {
            return week(userId);
        }
        Allocation allocation = flexiblePlan(userId).orElseThrow();
        Activity activity = alternatives(userId, slot, allocation).stream().filter(option -> option.id().equals(activityId))
                .findFirst().orElseThrow(() -> ApiException.invalid("invalid_activity", "Not one of the alternatives for this slot"));
        Choice choice = generator.swapTo(activity, slot.pillar(), input(userId, allocation, weekNumber(userId)));
        store.swap(userId, slotId, choice, files.releaseId());
        return week(userId);
    }

    WeekView skip(UUID userId, UUID slotId) {
        changeableSlot(userId, slotId);
        store.setStatus(userId, slotId, SlotStatus.SKIPPED);
        return week(userId);
    }

    ActivitySession session(UUID userId, UUID slotId) {
        Slot slot = slot(userId, slotId);
        Activity activity = catalogue.get(slot.activityId());
        Version version = version(activity, slot.versionId());
        String disclaimer = activity.pillars().contains(Pillar.MOVE) ? config.exerciseDisclaimer().text() : null;
        // There are no recordings yet, so no audio URL (D-22)
        return new ActivitySession(slotId, ActivitySummary.of(activity, version),
                new VersionView(version.id(), version.minutes(), version.eyesOpen()), version.steps(), version.prompts(),
                version.rhythm(), null, disclaimer, activity.status() == Status.DRAFT);
    }

    /**
     * @param activityId what the user did, or null for the activity that the slot has now
     * @param finishedAt set by a client that may have been offline since, or null for now
     */
    record Completion(UUID id, int durationSeconds, @Nullable Integer minutesWalked, boolean stoppedEarly,
            @Nullable String activityId, @Nullable Instant finishedAt) {
    }

    /** Also accepts a slot from an earlier week, for a session that ran past midnight on Sunday or arrives late. */
    WeekView complete(UUID userId, UUID slotId, Completion completion) {
        store.lock(userId, clock.instant());
        // Before looking for the slot: it can be gone since, after stopping early and then changing the plan
        Optional<Session> earlier = store.session(userId, completion.id());
        if (earlier.isPresent()) {
            if (!earlier.get().slotId().equals(slotId) && !earlier.get().activityId().equals(completion.activityId())) {
                throw ApiException.conflict("completion_id_reused", "This completion ID belongs to another slot");
            }
            return week(userId);
        }
        // A device's clock can run ahead, but nothing is finished in the future
        Instant now = clock.instant();
        boolean late = completion.finishedAt() != null && completion.finishedAt().isBefore(now);
        Instant finishedAt = late ? completion.finishedAt() : now;
        LocalDate doneOn = accounts.today(userId);
        if (late) {
            ZoneId zone = accounts.get(userId).timeZone();
            if (finishedAt.isBefore(doneOn.minusDays(config.lateSyncDays()).atStartOfDay(zone).toInstant())) {
                throw ApiException.invalid("invalid_date", "This was finished too long ago");
            }
            doneOn = LocalDate.ofInstant(finishedAt, zone);
        }
        Slot slot = slot(userId, slotId);
        String activityId = completion.activityId() == null ? slot.activityId() : completion.activityId();
        if (!activityId.equals(slot.activityId())) {
            Activity done = catalogue.find(activityId).filter(activity -> activity.offeredIn().contains(OfferedIn.FLEXIBLE_PLAN))
                    .orElseThrow(() -> ApiException.invalid("invalid_activity", "Not an activity of the Flexible Plan"));
            if (!completion.stoppedEarly()) {
                slot = slotFor(userId, done, slot);
            }
        }
        store.addSession(userId, new Session(completion.id(), slot.id(), activityId, completion.stoppedEarly(),
                completion.durationSeconds(), completion.minutesWalked(), doneOn, null), finishedAt);
        if (!completion.stoppedEarly()) {
            store.setStatus(userId, slot.id(), SlotStatus.DONE);
            analytics.track(userId, "activity_completed",
                    Map.of("activity_id", activityId, "duration_s", completion.durationSeconds()));
        }
        return week(userId);
    }

    /**
     * Where an activity counts that was swapped for another one while the user did it: in the slot of that week that has
     * it by now, otherwise back in its own. If the other one is done already, it stays, and only the history has both.
     */
    private Slot slotFor(UUID userId, Activity done, Slot asked) {
        Optional<Slot> having = store.slots(userId, asked.weekId()).stream()
                .filter(slot -> slot.activityId().equals(done.id())).findFirst();
        if (having.isEmpty() && asked.status() != SlotStatus.DONE) {
            Allocation allocation = allocations.current(userId).orElseThrow();
            store.swap(userId, asked.id(), generator.swapTo(done, asked.pillar(), input(userId, allocation, weekNumber(userId))),
                    files.releaseId());
        }
        return having.orElse(asked);
    }

    WeekView rate(UUID userId, UUID slotId, int rating) {
        store.lock(userId, clock.instant());
        Slot slot = slot(userId, slotId);
        if (slot.status() != SlotStatus.DONE) {
            throw ApiException.conflict("not_done", "Only an activity that was done can be rated");
        }
        if (slot.rating() == null || slot.rating() != rating) {
            store.rate(userId, slotId, rating);
            analytics.track(userId, "activity_rated", Map.of("activity_id", slot.activityId(), "rating", rating));
        }
        return week(userId);
    }

    List<HistoryItem> history(UUID userId, @Nullable UUID before, int limit) {
        Place start = before == null ? null : store.placeOf(userId, before).or(() -> elsewhere.placeOf(userId, before))
                .orElseThrow(() -> ApiException.notFound("History item"));
        return Stream.concat(store.history(userId, start, limit).stream().map(this::finished),
                        elsewhere.finished(userId, start, limit).stream())
                .sorted(NEWEST_FIRST).limit(limit)
                .map(one -> new HistoryItem(one.place().id(), one.name(), one.pillars(), one.on(), one.minutes(), one.rating()))
                .toList();
    }

    private Finished finished(PlanStore.PastSession past) {
        Session session = past.session();
        Activity activity = catalogue.get(session.activityId());
        return new Finished(past.place(), activity.name(), activity.pillars(), session.doneOn(), minutes(session), session.rating());
    }

    /** The minutes the user gave for a walk, otherwise the time it took. */
    static int minutes(Session session) {
        return session.minutesWalked() != null ? session.minutesWalked()
                : Math.max(1, Math.round(session.durationSeconds() / 60f));
    }

    /**
     * Brings the plan up to date and returns this week. Creates the week when the last one is over, and plans again
     * what isn't done yet when the user has other focus areas.
     */
    private Optional<Week> currentWeek(UUID userId) {
        Optional<Allocation> allocation = flexiblePlan(userId);
        if (allocation.isEmpty()) {
            return Optional.empty();
        }
        LocalDate today = accounts.today(userId);
        Optional<Week> week = store.latestWeek(userId);
        if (week.isPresent() && isUpToDate(week.get(), allocation.get(), today)) {
            return week;
        }
        store.lock(userId, clock.instant());
        // Another request may have changed any of this while we waited
        allocation = flexiblePlan(userId);
        week = store.latestWeek(userId);
        if (allocation.isEmpty() || week.isPresent() && isUpToDate(week.get(), allocation.get(), today)) {
            return allocation.isEmpty() ? Optional.empty() : week;
        }
        return Optional.of(week.isPresent() && !week.get().end().isBefore(today)
                ? planAgain(userId, week.get(), allocation.get())
                : planNewWeek(userId, week, allocation.get(), today));
    }

    private static boolean isUpToDate(Week week, Allocation allocation, LocalDate today) {
        return !week.end().isBefore(today) && Set.copyOf(week.focusAreas()).equals(Set.copyOf(allocation.focusAreas()));
    }

    private Week planNewWeek(UUID userId, Optional<Week> previous, Allocation allocation, LocalDate today) {
        LocalDate acceptedOn = allocation.acceptedAt() == null ? today
                : allocation.acceptedAt().atZone(accounts.get(userId).timeZone()).toLocalDate();
        WeekDates dates = WeekDates.current(today, acceptedOn, previous.map(Week::end).orElse(null), config.week().firstWeekMinDays());
        int number = previous.map(Week::number).orElse(0) + 1;
        List<Choice> choices = generator.generate(input(userId, allocation, number), Set.of());
        Week week = store.addWeek(userId, number, dates, allocation, clock.instant());
        fillFreePositions(userId, week, Set.of(), choices);
        return week;
    }

    private Week planAgain(UUID userId, Week week, Allocation allocation) {
        store.removeSlotsNotDone(userId, week.id());
        List<Slot> done = store.slots(userId, week.id());
        List<Choice> choices = generator.generate(input(userId, allocation, week.number()),
                done.stream().map(Slot::activityId).toList());
        fillFreePositions(userId, week, done.stream().map(Slot::position).collect(Collectors.toSet()), choices);
        return store.changeFocus(userId, week, allocation);
    }

    private void fillFreePositions(UUID userId, Week week, Set<Integer> occupied, List<Choice> choices) {
        List<Integer> free = IntStream.rangeClosed(1, occupied.size() + choices.size() + config.week().maxSlots())
                .filter(position -> !occupied.contains(position)).boxed().toList();
        for (int i = 0; i < choices.size(); i++) {
            store.addSlot(userId, week.id(), free.get(i), choices.get(i), files.releaseId(), clock.instant());
        }
    }

    private WeekGenerator.Input input(UUID userId, Allocation allocation, int weekNumber) {
        Time time = time(userId, allocation);
        List<PastSlot> slots = store.pastSlots(userId);
        Map<String, List<Integer>> stressChanges = StressHistory.changesAfter(store.daysDone(userId),
                checkins.latest(userId, config.learning().checkinsConsidered()));
        Set<String> lastWeek = slots.stream().filter(slot -> slot.weekNumber() == weekNumber - 1)
                .flatMap(slot -> Stream.of(slot.activityId(), slot.plannedActivityId())).collect(Collectors.toSet());
        return new WeekGenerator.Input(allocation, time.daysPerWeek(), time.minutesPerDay(), weekNumber,
                experience(slots, stressChanges), lastWeek);
    }

    private static Map<String, Experience> experience(List<PastSlot> slots, Map<String, List<Integer>> stressChanges) {
        Map<String, Experience> experience = new HashMap<>();
        for (PastSlot slot : slots) {
            // An activity that was swapped out counts as seen, so that it isn't offered again as something new
            for (String id : Stream.of(slot.activityId(), slot.plannedActivityId()).distinct().toList()) {
                Experience before = experience.getOrDefault(id, new Experience(List.of(),
                        stressChanges.getOrDefault(id, List.of()), null, null));
                boolean isInPlan = id.equals(slot.activityId());
                List<Integer> ratings = new ArrayList<>(before.ratings());
                if (isInPlan && slot.rating() != null) {
                    ratings.add(slot.rating());
                }
                Integer swappedTo = isInPlan && slot.reason() == Reason.CHOSEN_BY_USER ? Integer.valueOf(slot.weekNumber())
                        : before.lastSwappedToWeek();
                experience.put(id, new Experience(ratings, before.stressChanges(), slot.weekNumber(), swappedTo));
            }
        }
        return experience;
    }

    private record Time(int daysPerWeek, int minutesPerDay) {
    }

    /** What the user says now, so that a change in settings counts from the next week. */
    private Time time(UUID userId, Allocation allocation) {
        Account account = accounts.get(userId);
        Profile profile = account.profile();
        return profile.hasTimeCommitment() ? new Time(profile.daysPerWeek(), profile.minutesPerDay())
                : new Time(allocation.sessionsPerWeek(), allocation.minutesPerDay());
    }

    private Optional<Allocation> flexiblePlan(UUID userId) {
        return allocations.current(userId).filter(allocation -> allocation.plan() == Allocation.Plan.FLEXIBLE);
    }

    private int weekNumber(UUID userId) {
        return store.latestWeek(userId).orElseThrow().number();
    }

    private Slot slot(UUID userId, UUID slotId) {
        return store.slot(userId, slotId).orElseThrow(() -> ApiException.notFound("Slot"));
    }

    /** A slot of this week that isn't done yet, locked until the transaction ends. */
    private Slot changeableSlot(UUID userId, UUID slotId) {
        store.lock(userId, clock.instant());
        Optional<Week> week = currentWeek(userId);
        Slot slot = slot(userId, slotId);
        if (week.isEmpty() || !slot.weekId().equals(week.get().id())) {
            throw ApiException.conflict("week_over", "This slot isn't part of the current week");
        }
        if (slot.status() == SlotStatus.DONE) {
            throw ApiException.conflict("already_done", "This activity is already done");
        }
        return slot;
    }

    private List<Activity> alternatives(UUID userId, Slot slot, Allocation allocation) {
        List<String> otherSlots = store.slots(userId, slot.weekId()).stream().map(Slot::activityId)
                .filter(id -> !id.equals(slot.activityId())).toList();
        return generator.alternatives(input(userId, allocation, weekNumber(userId)), slot.pillar(), slot.activityId(), otherSlots);
    }

    private WeekView view(UUID userId, Week week) {
        List<SlotView> slots = store.slots(userId, week.id()).stream().map(slot -> {
            Activity activity = catalogue.get(slot.activityId());
            return new SlotView(slot.id(), slot.position(), slot.status(), slot.rating(),
                    ActivitySummary.of(activity, version(activity, slot.versionId())));
        }).toList();
        int done = (int) slots.stream().filter(slot -> slot.status() == SlotStatus.DONE).count();
        return new WeekView(WeekStatus.ACTIVE, week.start(), week.end(), done, slots.size(),
                store.finishedCount(userId) + elsewhere.finishedCount(userId), slots);
    }

    /** Falls back to the shortest version if a release has removed the planned one. */
    private static Version version(Activity activity, String versionId) {
        return activity.versions().stream().filter(version -> version.id().equals(versionId)).findFirst()
                .orElse(activity.versions().getFirst());
    }
}
