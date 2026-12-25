package app.alice.allocation.internal;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import app.alice.account.Accounts;
import app.alice.account.Profile;
import app.alice.allocation.Allocation;
import app.alice.allocation.Allocation.Condition;
import app.alice.allocation.Allocation.FocusArea;
import app.alice.allocation.Allocation.Pace;
import app.alice.allocation.Allocation.Plan;
import app.alice.allocation.Allocations;
import app.alice.allocation.Copy;
import app.alice.allocation.internal.AllocationStore.Choice;
import app.alice.allocation.internal.AllocationStore.MadeBy;
import app.alice.allocation.internal.AllocationStore.OfferReason;
import app.alice.allocation.internal.AllocationStore.OfferStatus;
import app.alice.allocation.internal.AllocationStore.Stored;
import app.alice.allocation.internal.Decision.FiredRule;
import app.alice.allocation.internal.Decision.WhyLine;
import app.alice.analytics.Analytics;
import app.alice.assessment.Assessments;
import app.alice.assessment.Assessments.Occasion;
import app.alice.checkin.Checkins;
import app.alice.common.ApiException;
import app.alice.config.ConfigFiles;
import app.alice.config.Release;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns finished questionnaires into offers, and answers into the plan in force.
 *
 * <p>The plan, focus areas and pace come from the user's newest choice and never change without them. Details that only
 * steer which version of an activity suits them (breathing, journalling, shorter meditations and so on) follow the
 * newest decision.
 *
 * <p>Answers read committed data, so that after waiting for the user's lock they see what the other request did.
 */
@Service
class AllocationService implements Allocations, Copy {

    private final AllocationStore store;
    private final AllocationRules rules;
    private final Texts texts;
    private final Assessments assessments;
    private final Accounts accounts;
    private final Checkins checkins;
    private final Release release;
    private final ConfigFiles configFiles;
    private final Analytics analytics;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    AllocationService(AllocationStore store, AllocationRules rules, Texts texts, Assessments assessments, Accounts accounts,
            Checkins checkins, Release release, ConfigFiles configFiles, Analytics analytics,
            ApplicationEventPublisher events, Clock clock) {
        this.store = store;
        this.rules = rules;
        this.texts = texts;
        this.assessments = assessments;
        this.accounts = accounts;
        this.checkins = checkins;
        this.release = release;
        this.configFiles = configFiles;
        this.analytics = analytics;
        this.events = events;
        this.clock = clock;
    }

    /**
     * The caller's transaction may have begun reading before an answer given in another tab at the same moment. That
     * answer still counts. At worst, the user sees one more offer.
     */
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void decide(Assessments.SetCompleted completed) {
        UUID userId = completed.userId();
        Occasion occasion = completed.occasion();
        store.lock(userId);
        Optional<Stored> last = store.newest(userId);
        if (last.isPresent() && (occasion == Occasion.ONBOARDING || !isWorthChecking(occasion))) {
            return;
        }
        Inputs inputs = inputs(userId);
        List<FiredRule> fired = new ArrayList<>();
        if (last.isPresent()) {
            Optional<FiredRule> check = rules.reallocationCheck(occasion, last.get().inputs(), inputs);
            if (check.isEmpty()) {
                return;
            }
            fired.add(check.get());
        }
        Decision decision = rules.decide(inputs);
        fired.addAll(decision.rules());

        PlanChoice inForce = store.choiceInForce(userId).map(Choice::plan).orElse(null);
        boolean offer = isOfferDue(userId, occasion, decision.result().recommended(), inForce);
        OfferReason reason = inForce == null ? OfferReason.FIRST : OfferReason.REASSESSMENT;
        boolean stored = store.add(new Stored(userId, UUID.randomUUID(), occasion, inputs, fired, decision.result(),
                configFiles.releaseId(), now(), offer ? OfferStatus.OPEN : OfferStatus.NONE, offer ? reason : null,
                null, null));
        if (stored && offer && reason == OfferReason.REASSESSMENT) {
            analytics.track(userId, "reallocation_offered", Map.of("reason", name(occasion)));
        }
    }

    /**
     * The monthly questionnaire can only change the need band, which matters once there is a Calm Programme (D-53). The
     * early triggers of R12 are looked at then, not after every check-in.
     */
    private boolean isWorthChecking(Occasion occasion) {
        return occasion != Occasion.MONTHLY || release.offered().calmProgramme();
    }

    /** Tells the other modules, so that a running programme follows the user's new time at once (R23). */
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void timeCommitmentChanged(Accounts.TimeCommitmentChanged change) {
        store.lock(change.userId());
        store.choiceInForce(change.userId()).ifPresent(choice ->
                events.publishEvent(new PlanChanged(change.userId(), allocation(change.userId(), choice))));
    }

    /**
     * Also makes room for a new offer by closing one that is out of date. After a decline, only the checks between the
     * reassessments wait: weeks 4 and 8 always lead to an offer if the result differs (R12).
     */
    private boolean isOfferDue(UUID userId, Occasion occasion, PlanChoice recommended, @Nullable PlanChoice inForce) {
        OfferPolicy.Answered lastAnswer = store.lastAnswered(userId).map(answered -> new OfferPolicy.Answered(
                answered.result().recommended(),
                answered.offerStatus() == OfferStatus.DECLINED ? localDate(userId, answered.decidedAt()) : null)).orElse(null);
        int waitDays = occasion == Occasion.MONTHLY ? rules.config().reallocation().waitDaysAfterDecline() : 0;
        boolean due = OfferPolicy.isDue(recommended, inForce, lastAnswer, accounts.today(userId), waitDays);
        Optional<Stored> open = store.openOffer(userId);
        if (open.isEmpty()) {
            return due;
        }
        if (due && open.get().result().recommended().looksLike(recommended)) {
            return false;
        }
        store.close(userId, open.get().id(), OfferStatus.REPLACED, now());
        return due;
    }

    private Inputs inputs(UUID userId) {
        Profile profile = accounts.get(userId).profile();
        Time time = time(profile);
        LocalDate today = accounts.today(userId);
        int days = rules.config().reallocation().dailyStressDays();
        return new Inputs(assessments.latestScores(userId), time.daysPerWeek(), time.minutesPerDay(),
                profile.willingToFollowPlan(), profile.bmi(), release.offered(), averageStress(userId, today),
                averageStress(userId, today.minusDays(days)));
    }

    /** The average of the days up to and including this one. */
    private @Nullable Double averageStress(UUID userId, LocalDate lastDay) {
        int days = rules.config().reallocation().dailyStressDays();
        OptionalDouble average = checkins.averageStress(userId, lastDay.minusDays(days - 1L), lastDay);
        return average.isPresent() ? average.getAsDouble() : null;
    }

    @Transactional
    Overview overview(UUID userId) {
        Optional<Stored> offer = store.openOffer(userId);
        if (offer.isPresent() && offer.get().shownAt() == null && store.markShown(userId, offer.get().id(), now())) {
            trackShown(offer.get());
        }
        return new Overview(offer.map(this::offer).orElse(null), currentPlan(userId));
    }

    /**
     * Safe to repeat: the first answer counts.
     *
     * @param plan       null keeps what was recommended
     * @param focusAreas null keeps what was recommended
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @Nullable CurrentPlan accept(UUID userId, UUID offerId, @Nullable Plan plan, @Nullable List<FocusArea> focusAreas) {
        store.lock(userId);
        Stored offer = store.offer(userId, offerId).orElseThrow(() -> ApiException.notFound("Offer"));
        if (offer.offerStatus() == OfferStatus.ACCEPTED || offer.offerStatus() == OfferStatus.CHANGED) {
            return currentPlan(userId);
        }
        requireOpen(offer);
        PlanChoice recommended = offer.result().recommended();
        PlanChoice chosen = new PlanChoice(plan == null ? recommended.plan() : plan,
                focusAreas == null ? recommended.focusAreas() : focusAreas, paceAfterAccepting(userId, offer));
        if (chosen.plan() == Plan.CORE_ONLY) {
            throw ApiException.invalid("invalid_plan", "Decline the offer to keep only the core features");
        }
        requireOffered(chosen.plan());

        boolean changed = !chosen.looksLike(recommended);
        store.close(userId, offerId, changed ? OfferStatus.CHANGED : OfferStatus.ACCEPTED, now());
        analytics.track(userId, "allocation_accepted", Map.of());
        if (changed) {
            analytics.track(userId, "allocation_changed", Map.of("from", describe(recommended), "to", describe(chosen)));
        }
        putInForce(userId, offerId, MadeBy.ACCEPT, chosen);
        return currentPlan(userId);
    }

    /** The offer names a pace only for the Calm Programme. Otherwise the pace of the plan in force stays. */
    private Pace paceAfterAccepting(UUID userId, Stored offer) {
        Time time = time(accounts.get(userId).profile());
        Optional<Choice> inForce = store.choiceInForce(userId).filter(choice -> choice.plan().plan() != Plan.CORE_ONLY);
        return offer.result().recommended().plan() == Plan.CALM || inForce.isEmpty() ? pace(offer, time)
                : pace(inForce.get(), time);
    }

    /** What the user chose, for as many days as they chose it for. See {@link AllocationRules#pace}. */
    private Pace pace(Choice choice, Time time) {
        return time.daysPerWeek() == choice.daysPerWeek() ? choice.plan().pace()
                : rules.pace(store.newest(choice.userId()).orElseThrow().inputs(), time.daysPerWeek());
    }

    private Pace pace(Stored offer, Time time) {
        return time.daysPerWeek() == offer.inputs().daysPerWeek() ? offer.result().recommended().pace()
                : rules.pace(offer.inputs(), time.daysPerWeek());
    }

    /** Someone without a plan keeps the core features only (D-54). Someone with a plan keeps that plan. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @Nullable CurrentPlan decline(UUID userId, UUID offerId) {
        store.lock(userId);
        Stored offer = store.offer(userId, offerId).orElseThrow(() -> ApiException.notFound("Offer"));
        if (offer.offerStatus() == OfferStatus.DECLINED) {
            return currentPlan(userId);
        }
        requireOpen(offer);
        store.close(userId, offerId, OfferStatus.DECLINED, now());
        if (store.choiceInForce(userId).isEmpty()) {
            PlanChoice recommended = offer.result().recommended();
            putInForce(userId, offerId, MadeBy.DECLINE, new PlanChoice(Plan.CORE_ONLY, recommended.focusAreas(),
                    pace(offer, time(accounts.get(userId).profile()))));
        }
        return currentPlan(userId);
    }

    /** A change in settings (P7). Null keeps the current value. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @Nullable CurrentPlan change(UUID userId, @Nullable Plan plan, @Nullable List<FocusArea> focusAreas, @Nullable Pace pace) {
        store.lock(userId);
        Choice inForce = store.choiceInForce(userId).orElseThrow(
                () -> ApiException.conflict("no_plan_yet", "The user hasn't answered their first offer"));
        PlanChoice before = new PlanChoice(inForce.plan().plan(), inForce.plan().focusAreas(),
                pace(inForce, time(accounts.get(userId).profile())));
        PlanChoice after = new PlanChoice(plan == null ? before.plan() : plan,
                focusAreas == null ? before.focusAreas() : focusAreas, pace == null ? before.pace() : pace);
        if (after.equals(before)) {
            return currentPlan(userId);
        }
        if (after.plan() != before.plan()) {
            requireOffered(after.plan());
        }
        analytics.track(userId, "allocation_changed", Map.of("from", describe(before), "to", describe(after)));
        putInForce(userId, store.newest(userId).orElseThrow().id(), MadeBy.SETTINGS, after);
        store.openOffer(userId).filter(offer -> offer.result().recommended().looksLike(after))
                .ifPresent(offer -> store.close(userId, offer.id(), OfferStatus.ACCEPTED, now()));
        return currentPlan(userId);
    }

    @Override
    public Optional<Allocation> current(UUID userId) {
        return store.choiceInForce(userId).map(choice -> allocation(userId, choice));
    }

    @Override
    public Map<String, String> textsFor(UUID userId) {
        return texts.inTone(store.newest(userId).map(newest -> newest.result().tone()).orElse(ToneProfile.NEUTRAL));
    }

    private static void requireOpen(Stored offer) {
        if (offer.offerStatus() != OfferStatus.OPEN) {
            throw ApiException.conflict("offer_closed", "The offer is " + name(offer.offerStatus()));
        }
    }

    private void requireOffered(Plan plan) {
        if (plan == Plan.CALM && !release.offered().calmProgramme()) {
            throw ApiException.invalid("invalid_plan", "The Calm Programme isn't offered in this release");
        }
    }

    private void putInForce(UUID userId, UUID allocationId, MadeBy madeBy, PlanChoice plan) {
        Plan before = store.choiceInForce(userId).map(choice -> choice.plan().plan()).orElse(null);
        Time time = time(accounts.get(userId).profile());
        Choice choice = new Choice(userId, allocationId, madeBy, plan, time.daysPerWeek(),
                rules.sessionsPerWeek(plan.plan(), plan.pace(), time.daysPerWeek()), time.minutesPerDay(), now());
        store.add(choice);
        if (before != null && before != plan.plan()) {
            analytics.track(userId, "tier_changed", Map.of("from", name(before), "to", name(plan.plan()), "initiated_by",
                    madeBy == MadeBy.SETTINGS ? "user" : "offer"));
        }
        events.publishEvent(new PlanChanged(userId, allocation(userId, choice)));
    }

    private Allocation allocation(UUID userId, Choice choice) {
        Stored newest = store.newest(userId).orElseThrow();
        Decision.Result details = newest.result();
        Time time = time(accounts.get(userId).profile());
        return new Allocation(newest.id(), choice.plan().plan(), pace(choice, time), choice.plan().focusAreas(),
                details.breathing(), details.journalling(), details.shorterMeditations(), details.imagery(),
                details.chairMovement(), conditions(userId, details), sessionsPerWeek(choice, time), time.minutesPerDay(),
                choice.madeBy() == MadeBy.DECLINE ? null : choice.chosenAt());
    }

    /** Daily stress is the one condition that changes between questionnaires, so it is read afresh. */
    private Set<Condition> conditions(UUID userId, Decision.Result details) {
        Set<Condition> conditions = EnumSet.noneOf(Condition.class);
        conditions.addAll(details.recommendedFor());
        conditions.remove(Condition.HIGH_DAILY_STRESS);
        if (rules.isHighDailyStress(averageStress(userId, accounts.today(userId)))) {
            conditions.add(Condition.HIGH_DAILY_STRESS);
        }
        return conditions;
    }

    /**
     * Follows a new time commitment at once, because that is the user's own change (R23). A changed rule waits for the
     * next reassessment or choice (D-67).
     */
    private int sessionsPerWeek(Choice choice, Time time) {
        return time.daysPerWeek() == choice.daysPerWeek() ? choice.sessionsPerWeek()
                : rules.sessionsPerWeek(choice.plan().plan(), pace(choice, time), time.daysPerWeek());
    }

    private @Nullable CurrentPlan currentPlan(UUID userId) {
        return store.choiceInForce(userId).map(choice -> {
            Time time = time(accounts.get(userId).profile());
            return new CurrentPlan(choice.plan().plan(), choice.plan().focusAreas(), sessionsPerWeek(choice, time),
                    time.minutesPerDay(), pace(choice, time), localDate(userId, choice.chosenAt()));
        }).orElse(null);
    }

    private Offer offer(Stored offer) {
        Decision.Result result = offer.result();
        PlanChoice recommended = result.recommended();
        Time time = time(accounts.get(offer.userId()).profile());
        Pace pace = pace(offer, time);
        List<WhyLine> why = new ArrayList<>(result.why());
        if (offer.offerReason() == OfferReason.REASSESSMENT) {
            why.addFirst(WhyLine.LATEST_ANSWERS);
        }
        return new Offer(offer.id(), offer.offerReason(), recommended.plan(), texts.style(result.style()),
                recommended.focusAreas(), rules.sessionsPerWeek(recommended.plan(), pace, time.daysPerWeek()),
                time.minutesPerDay(), texts.why(why),
                recommended.plan() == Plan.CALM ? new Calm(pace) : null);
    }

    private void trackShown(Stored offer) {
        PlanChoice recommended = offer.result().recommended();
        Pace pace = pace(offer, time(accounts.get(offer.userId()).profile()));
        Map<String, Object> properties = new HashMap<>(Map.of("tier", name(recommended.plan()), "pace", name(pace),
                "lead_pillars", focusNames(recommended), "rule_version", offer.releaseId()));
        if (!offer.result().addOnFirst().isEmpty()) {
            properties.put("add_on", names(offer.result().addOnFirst()));
        }
        analytics.track(offer.userId(), "allocation_shown", properties);
    }

    private Time time(Profile profile) {
        AllocationConfig.WhenNotGiven fallback = rules.config().timeCommitment().whenNotGiven();
        return new Time(profile.daysPerWeek() == null ? fallback.daysPerWeek() : profile.daysPerWeek(),
                profile.minutesPerDay() == null ? fallback.minutesPerDay() : profile.minutesPerDay());
    }

    private LocalDate localDate(UUID userId, Instant instant) {
        return instant.atZone(accounts.get(userId).timeZone()).toLocalDate();
    }

    /** The database keeps microseconds. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static String describe(PlanChoice plan) {
        return "%s, %s, %s".formatted(name(plan.plan()), focusNames(plan), name(plan.pace()));
    }

    private static String focusNames(PlanChoice plan) {
        return names(plan.focusAreas());
    }

    private static String names(List<? extends Enum<?>> values) {
        return values.stream().map(AllocationService::name).collect(Collectors.joining("+"));
    }

    private static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private record Time(int daysPerWeek, int minutesPerDay) {
    }

    record Overview(@Nullable Offer offer, @Nullable CurrentPlan current) {
    }

    record Offer(UUID id, OfferReason reason, Plan plan, List<String> style, List<FocusArea> focusAreas, int sessionsPerWeek,
            int minutesPerDay, List<String> why, @Nullable Calm calm) {
    }

    record Calm(Pace pace) {
    }

    record CurrentPlan(Plan plan, List<FocusArea> focusAreas, int sessionsPerWeek, int minutesPerDay, Pace pace,
            LocalDate since) {
    }
}
