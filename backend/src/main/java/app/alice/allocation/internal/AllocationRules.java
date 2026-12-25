package app.alice.allocation.internal;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import app.alice.allocation.Allocation.Breathing;
import app.alice.allocation.Allocation.Condition;
import app.alice.allocation.Allocation.FocusArea;
import app.alice.allocation.Allocation.Journalling;
import app.alice.allocation.Allocation.LifeArea;
import app.alice.allocation.Allocation.Need;
import app.alice.allocation.Allocation.Pace;
import app.alice.allocation.Allocation.Plan;
import app.alice.allocation.internal.Decision.FiredRule;
import app.alice.allocation.internal.Decision.StartToRun;
import app.alice.allocation.internal.Decision.StyleLine;
import app.alice.allocation.internal.Decision.WhyLine;
import app.alice.allocation.internal.ToneProfile.Dimension;
import app.alice.allocation.internal.ToneProfile.Style;
import app.alice.assessment.Assessments.Occasion;
import app.alice.assessment.ScoreKey;
import org.jspecify.annotations.Nullable;

import static app.alice.assessment.ScoreKey.*;

/**
 * The allocation rules (specification section 5): the same inputs always give the same decision.
 *
 * <p>R14 to R16 (social group, group prominence, leaderboards) are not built: there are no groups yet (D-01).
 */
final class AllocationRules {

    /** Ratings that the add-on offer (R11) looks at. Equal ratings keep this order, but then the user chooses. */
    private static final Map<LifeArea, ScoreKey> LIFE_AREAS = new EnumMap<>(Map.of(LifeArea.MONEY, LIFE_MONEY,
            LifeArea.WORK, LIFE_WORK, LifeArea.UNCERTAINTY, LIFE_UNCERTAINTY, LifeArea.HEALTH, LIFE_HEALTH,
            LifeArea.OTHER, LIFE_OTHER));

    /** Averages such as 5/3 and 11/3 are exactly 2 apart, but not when they are stored as doubles. */
    private static final double ROUNDING = 1e-9;

    private final AllocationConfig config;
    private final ToneRules toneRules;

    AllocationRules(AllocationConfig config, ToneRules toneRules) {
        this.config = config;
        this.toneRules = toneRules;
    }

    Decision decide(Inputs in) {
        List<FiredRule> fired = new ArrayList<>();

        Need need = need(in, fired);
        boolean structureSuited = structureSuited(in, fired);
        Plan plan = plan(need, structureSuited, in, fired);
        Pace pace = pace(in, in.daysPerWeek());
        if (hasGentlerProfile(in)) {
            fired.add(new FiredRule("R07", scores(in, NEUROTICISM, STICSA_TRAIT), "pace gentler"));
        }
        List<FocusArea> focusAreas = focusAreas(in, fired);
        List<LifeArea> addOnAreas = addOnAreas(in);
        List<LifeArea> addOnFirst = highestRated(addOnAreas, in, fired);
        StartToRun startToRun = startToRun(in, fired);
        List<Journalling> journalling = journalling(in, fired);
        ToneProfile tone = tone(in, fired);
        boolean imagery = imagery(in, fired);
        boolean chairMovement = chairMovement(in, fired);
        boolean shorterMeditations = shorterMeditations(in, fired);
        AllocationConfig.Schedule addOnSchedule = addOnAreas.isEmpty() ? null : addOnSchedule(pace, addOnFirst, fired);
        int sessionsPerWeek = sessionsPerWeek(plan, pace, in.daysPerWeek());
        boolean shortestVersionsOnly = in.minutesPerDay() < config.timeCommitment().shortestVersionsBelowMinutes();
        boolean extendedPractice = !shorterMeditations
                && in.minutesPerDay() >= config.timeCommitment().extendedPracticeMinutesAtLeast();
        fired.add(new FiredRule("R23", inputs("days_per_week", in.daysPerWeek(), "minutes_per_day", in.minutesPerDay()),
                sessionsPerWeek + " sessions a week" + (shortestVersionsOnly ? ", shortest versions only" : "")));

        return new Decision(new Decision.Result(need, structureSuited, new PlanChoice(plan, focusAreas, pace),
                sessionsPerWeek, in.minutesPerDay(), addOnAreas, addOnFirst, addOnSchedule, journalling,
                breathing(in, fired), imagery, chairMovement, shorterMeditations, extendedPractice, shortestVersionsOnly,
                startToRun, conditions(in), tone,
                styleLines(tone.on(Dimension.DIRECTNESS), tone.on(Dimension.SOCIAL_FRAMING), focusAreas),
                whyLines(plan, focusAreas, sessionsPerWeek <= in.daysPerWeek())), fired);
    }

    /**
     * R12: whether to run the rules again. Weeks 4 and 8 always do. Between them, a clear change in either stress
     * measure does (D-53 says when that is used), and so do the first answers to questions that a new release asks.
     *
     * @param last the inputs of the previous decision
     */
    Optional<FiredRule> reallocationCheck(Occasion occasion, Inputs last, Inputs now) {
        if (occasion == Occasion.WEEK_4 || occasion == Occasion.WEEK_8) {
            return Optional.of(new FiredRule("R12", inputs("occasion", name(occasion)), "check again: scheduled"));
        }
        if (!last.scores().keySet().containsAll(now.scores().keySet())
                || last.willingToFollowPlan() == null && now.willingToFollowPlan() != null
                || last.bmi() == null && now.bmi() != null) {
            return Optional.of(new FiredRule("R12", inputs("occasion", name(occasion)),
                    "check again: questions answered for the first time"));
        }
        int perceivedStressChange = Math.abs(now.score(PSS10) - last.score(PSS10));
        if (perceivedStressChange >= config.reallocation().perceivedStressChangeAtLeast()) {
            return Optional.of(new FiredRule("R12", inputs("pss10_before", last.score(PSS10), "pss10", now.score(PSS10)),
                    "check again: perceived stress changed"));
        }
        if (now.dailyStress() != null && now.dailyStressBefore() != null && Math.abs(now.dailyStress()
                - now.dailyStressBefore()) + ROUNDING >= config.reallocation().dailyStressChangeAtLeast()) {
            return Optional.of(new FiredRule("R12", inputs("daily_stress_before", now.dailyStressBefore(), "daily_stress",
                    now.dailyStress()), "check again: daily stress changed"));
        }
        return Optional.empty();
    }

    /**
     * Worked out for everyone, because add-ons need it too (R07). R23 can only make it gentler.
     *
     * @param daysPerWeek what the user has now, which may differ from what they had when the inputs were taken
     */
    Pace pace(Inputs in, int daysPerWeek) {
        return hasGentlerProfile(in) || daysPerWeek <= config.timeCommitment().gentlerDaysAtMost()
                ? Pace.GENTLER : Pace.STANDARD;
    }

    /** R07 against R23: the lower number wins (DECISIONS section 4). The Flexible Plan follows D-46. */
    int sessionsPerWeek(Plan plan, Pace pace, int daysPerWeek) {
        AllocationConfig.TimeCommitment time = config.timeCommitment();
        return switch (plan) {
            case CORE_ONLY -> 0;
            case FLEXIBLE -> Math.min(time.flexibleSessionsAtMost(), daysPerWeek);
            case CALM -> {
                int byPace = pace == Pace.GENTLER ? time.calmGentlerSessions() : time.calmStandardSessions();
                int byDays = Math.max(time.calmGentlerSessions(), daysPerWeek);
                yield Math.min(byPace, byDays);
            }
        };
    }

    boolean isHighDailyStress(@Nullable Double averageStress) {
        return averageStress != null && averageStress >= config.catalogueConditions().highDailyStressAtLeast();
    }

    AllocationConfig config() {
        return config;
    }

    private Need need(Inputs in, List<FiredRule> fired) {
        AllocationConfig.NeedBand cut = config.needBand();
        int perceivedStress = in.score(PSS10);
        int stateAnxiety = in.score(STICSA_STATE);
        Need need;
        String rule;
        if (perceivedStress >= cut.elevatedPerceivedStressAtLeast() || stateAnxiety >= cut.elevatedStateAnxietyAtLeast()) {
            need = Need.ELEVATED;
            rule = "R03";
        } else if (perceivedStress >= cut.moderatePerceivedStressAtLeast()) {
            need = Need.MODERATE;
            rule = "R02";
        } else {
            need = Need.LOW;
            rule = "R01";
        }
        fired.add(new FiredRule(rule, scores(in, PSS10, STICSA_STATE), "need " + name(need)));
        return need;
    }

    private boolean structureSuited(Inputs in, List<FiredRule> fired) {
        boolean suited = in.score(CONSCIENTIOUSNESS) >= config.structureFit().conscientiousnessAtLeast()
                && Boolean.TRUE.equals(in.willingToFollowPlan());
        if (suited) {
            Map<String, Object> looked = scores(in, CONSCIENTIOUSNESS);
            looked.put("willing_to_follow_plan", true);
            fired.add(new FiredRule("R04", looked, "suited to structure"));
        }
        return suited;
    }

    private static Plan plan(Need need, boolean structureSuited, Inputs in, List<FiredRule> fired) {
        Map<String, Object> looked = inputs("need", name(need), "structure_suited", structureSuited,
                "calm_programme_offered", in.offered().calmProgramme());
        if (need == Need.ELEVATED && structureSuited) {
            if (in.offered().calmProgramme()) {
                fired.add(new FiredRule("R05", looked, "plan calm"));
                return Plan.CALM;
            }
            fired.add(new FiredRule("R05", looked, "plan flexible, because this release has no Calm Programme (D-45)"));
            return Plan.FLEXIBLE;
        }
        fired.add(new FiredRule("R06", looked, "plan flexible"));
        return Plan.FLEXIBLE;
    }

    private boolean hasGentlerProfile(Inputs in) {
        return in.score(NEUROTICISM) >= config.gentlerPace().neuroticismAtLeast()
                || in.score(STICSA_TRAIT) >= config.gentlerPace().traitAnxietyAtLeast();
    }

    /**
     * Never more than two: Calm only leads when neither Move nor Connect does (R10), so three can't qualify and no
     * order between them is needed.
     */
    private List<FocusArea> focusAreas(Inputs in, List<FiredRule> fired) {
        List<FocusArea> areas = new ArrayList<>();
        if (in.score(ACTIVE_DAYS) <= config.focusArea().moveActiveDaysAtMost()) {
            areas.add(FocusArea.MOVE);
            fired.add(new FiredRule("R08", scores(in, ACTIVE_DAYS), "focus move"));
        }
        if (in.score(LONELINESS) >= config.focusArea().connectLonelinessAtLeast()
                || in.score(POSITIVE_RELATIONS) <= config.focusArea().connectPositiveRelationsAtMost()) {
            areas.add(FocusArea.CONNECT);
            fired.add(new FiredRule("R09", scores(in, LONELINESS, POSITIVE_RELATIONS), "focus connect"));
        }
        if (areas.isEmpty()) {
            areas.add(FocusArea.CALM);
            fired.add(new FiredRule("R10", scores(in, ACTIVE_DAYS, LONELINESS, POSITIVE_RELATIONS), "focus calm"));
        }
        return areas;
    }

    private List<LifeArea> addOnAreas(Inputs in) {
        if (!in.offered().addOns()) {
            return List.of();
        }
        return LIFE_AREAS.keySet().stream().filter(area -> rating(in, area) >= config.addOn().lifeAreaAtLeast())
                .sorted(Comparator.comparingInt((LifeArea area) -> rating(in, area)).reversed()).toList();
    }

    private static List<LifeArea> highestRated(List<LifeArea> addOnAreas, Inputs in, List<FiredRule> fired) {
        List<LifeArea> first = addOnAreas.stream()
                .filter(area -> rating(in, area) == rating(in, addOnAreas.getFirst())).toList();
        if (!first.isEmpty()) {
            fired.add(new FiredRule("R11", scores(in, LIFE_AREAS.values().toArray(ScoreKey[]::new)),
                    first.size() == 1 ? "offer add-on " + name(first.getFirst()) : "the user chooses between " + names(first)));
        }
        return first;
    }

    private static int rating(Inputs in, LifeArea area) {
        Integer rating = in.scoreIfAsked(LIFE_AREAS.get(area));
        return rating == null ? 0 : rating;
    }

    private AllocationConfig.Schedule addOnSchedule(Pace pace, List<LifeArea> first, List<FiredRule> fired) {
        AllocationConfig.Schedule schedule = pace == Pace.GENTLER ? config.addOn().gentler() : config.addOn().standard();
        fired.add(new FiredRule("R22", inputs("pace", name(pace), "add_on", names(first)),
                schedule.sessionsPerWeek() + " a week for " + schedule.weeks() + " weeks"
                        + (first.contains(LifeArea.HEALTH) ? ", no body scan during the health add-on" : "")));
        return schedule;
    }

    /** The main goal isn't asked yet (D-43), so this answers "which version, if they wanted one". */
    private StartToRun startToRun(Inputs in, List<FiredRule> fired) {
        AllocationConfig.StartToRun cut = config.startToRun();
        int fitness = in.score(PERCEIVED_FITNESS);
        boolean walk = atLeast(in.bmi(), cut.walkBmiAtLeast()) || fitness <= cut.walkFitnessAtMost();
        boolean shortDistance = fitness <= cut.shortDistanceFitnessAtMost()
                || in.score(ACTIVE_DAYS) <= cut.shortDistanceActiveDaysAtMost();
        StartToRun version;
        if (in.daysPerWeek() < cut.daysPerWeekAtLeast() || in.minutesPerDay() < cut.minutesPerDayAtLeast()) {
            version = StartToRun.JUST_WALK;
        } else if (walk) {
            version = shortDistance ? StartToRun.WALK_3K : StartToRun.WALK_5K;
        } else {
            version = shortDistance ? StartToRun.RUN_3K : StartToRun.RUN_5K;
        }
        Map<String, Object> looked = scores(in, PERCEIVED_FITNESS, ACTIVE_DAYS);
        looked.put("bmi", in.bmi());
        looked.put("days_per_week", in.daysPerWeek());
        looked.put("minutes_per_day", in.minutesPerDay());
        fired.add(new FiredRule("R13", looked, name(version) + ", not offered in this release"));
        return version;
    }

    /** R17 with D-51: expressive writing counts its two conditions only together. */
    private List<Journalling> journalling(Inputs in, List<FiredRule> fired) {
        AllocationConfig.Journalling cut = config.journalling();
        int conscientiousness = in.score(CONSCIENTIOUSNESS);
        int neuroticism = in.score(NEUROTICISM);
        int openness = in.score(OPENNESS);

        Map<Journalling, Integer> met = new EnumMap<>(Journalling.class);
        met.put(Journalling.EXPRESSIVE, openness >= cut.expressiveOpennessAtLeast()
                && neuroticism <= cut.expressiveNeuroticismAtMost() ? 2 : 0);
        met.put(Journalling.GRATITUDE, count(neuroticism >= cut.gratitudeNeuroticismAtLeast(),
                in.score(POSITIVE_RELATIONS) <= cut.gratitudePositiveRelationsAtMost(),
                in.score(SELF_ACCEPTANCE) <= cut.gratitudeSelfAcceptanceAtMost()));
        met.put(Journalling.BEST_POSSIBLE_SELF, count(in.score(PURPOSE_IN_LIFE) <= cut.bestSelfPurposeAtMost(),
                in.score(PERSONAL_GROWTH) <= cut.bestSelfGrowthAtMost()));
        met.put(Journalling.BRIEF_PROMPTED, count(conscientiousness <= cut.briefConscientiousnessAtMost(),
                openness <= cut.briefOpennessAtMost()));

        int most = met.values().stream().mapToInt(Integer::intValue).max().orElseThrow();
        List<Journalling> best = met.keySet().stream().filter(type -> met.get(type) == most).toList();
        if (most == 0) {
            best = List.of(Journalling.BRIEF_PROMPTED);
        } else if (best.size() > 1 && best.contains(Journalling.BEST_POSSIBLE_SELF)
                && conscientiousness >= cut.bestSelfFavouredConscientiousnessAtLeast()) {
            best = List.of(Journalling.BEST_POSSIBLE_SELF);
        }
        fired.add(new FiredRule("R17", scores(in, CONSCIENTIOUSNESS, NEUROTICISM, OPENNESS, POSITIVE_RELATIONS,
                SELF_ACCEPTANCE, PURPOSE_IN_LIFE, PERSONAL_GROWTH),
                best.size() == 1 ? "journalling " + name(best.getFirst()) : "the user chooses between " + names(best)));
        return best;
    }

    private ToneProfile tone(Inputs in, List<FiredRule> fired) {
        ToneRules.Toned toned = toneRules.apply(in.scores());
        fired.add(new FiredRule("R18", scores(in, CONSCIENTIOUSNESS, NEUROTICISM, EXTRAVERSION, OPENNESS, AGREEABLENESS,
                HYPERCOMPETITIVE, SELF_DEVELOPMENTAL, AUTONOMY, ENVIRONMENTAL_MASTERY, PERSONAL_GROWTH, POSITIVE_RELATIONS,
                PURPOSE_IN_LIFE, SELF_ACCEPTANCE), "tone rules " + String.join(", ", toned.rules())));
        return toned.profile();
    }

    private boolean imagery(Inputs in, List<FiredRule> fired) {
        Integer vividness = in.scoreIfAsked(IMAGERY);
        boolean available = vividness != null && vividness >= config.imagery().imageryAtLeast();
        fired.add(new FiredRule("R19", scores(in, IMAGERY), available ? "imagery versions available"
                : vividness == null ? "no imagery, because it was never asked (D-43)" : "no imagery"));
        return available;
    }

    private boolean chairMovement(Inputs in, List<FiredRule> fired) {
        boolean chair = in.score(PERCEIVED_FITNESS) <= config.chairMovement().fitnessAtMost()
                || atLeast(in.bmi(), config.chairMovement().bmiAtLeast());
        if (chair) {
            Map<String, Object> looked = scores(in, PERCEIVED_FITNESS);
            looked.put("bmi", in.bmi());
            fired.add(new FiredRule("R20", looked, "chair-based mindful movement"));
        }
        return chair;
    }

    private boolean shorterMeditations(Inputs in, List<FiredRule> fired) {
        boolean shorter = in.score(STICSA_TRAIT) >= config.shorterMeditations().traitAnxietyAtLeast();
        if (shorter) {
            fired.add(new FiredRule("R21", scores(in, STICSA_TRAIT),
                    "shorter versions with eyes open, no extended practice by default"));
        }
        return shorter;
    }

    /** D-50. Not one of the numbered rules, so it is logged under the decision that defines it. */
    private Breathing breathing(Inputs in, List<FiredRule> fired) {
        Breathing breathing;
        if (isHigherAnxiety(in)) {
            breathing = Breathing.BOX;
        } else if (hasLowerFitness(in)) {
            breathing = Breathing.RESONANCE;
        } else {
            breathing = Breathing.CYCLIC_SIGHING;
        }
        fired.add(new FiredRule("D-50", scores(in, STICSA_STATE, STICSA_TRAIT, PERCEIVED_FITNESS),
                "breathing " + name(breathing)));
        return breathing;
    }

    private Set<Condition> conditions(Inputs in) {
        AllocationConfig.FocusAreas focus = config.focusArea();
        Map<Condition, Boolean> met = new EnumMap<>(Condition.class);
        met.put(Condition.LOW_ACTIVITY, in.score(ACTIVE_DAYS) <= focus.moveActiveDaysAtMost());
        met.put(Condition.LONELY, in.score(LONELINESS) >= focus.connectLonelinessAtLeast());
        met.put(Condition.LOW_POSITIVE_RELATIONS, in.score(POSITIVE_RELATIONS) <= focus.connectPositiveRelationsAtMost());
        met.put(Condition.HIGHER_ANXIETY, isHigherAnxiety(in));
        met.put(Condition.LOWER_FITNESS, hasLowerFitness(in));
        met.put(Condition.LOW_CONSCIENTIOUSNESS,
                in.score(CONSCIENTIOUSNESS) <= config.catalogueConditions().lowConscientiousnessAtMost());
        met.put(Condition.LOW_OPENNESS, in.score(OPENNESS) <= config.journalling().briefOpennessAtMost());
        met.put(Condition.LOW_SELF_ACCEPTANCE,
                in.score(SELF_ACCEPTANCE) <= config.catalogueConditions().lowSelfAcceptanceAtMost());
        met.put(Condition.HIGH_DAILY_STRESS, isHighDailyStress(in.dailyStress()));

        Set<Condition> conditions = EnumSet.noneOf(Condition.class);
        met.forEach((condition, applies) -> {
            if (applies) {
                conditions.add(condition);
            }
        });
        return conditions;
    }

    private boolean isHigherAnxiety(Inputs in) {
        return in.score(STICSA_STATE) >= config.breathing().boxStateAnxietyAtLeast()
                || in.score(STICSA_TRAIT) >= config.breathing().boxTraitAnxietyAtLeast();
    }

    private boolean hasLowerFitness(Inputs in) {
        return in.score(PERCEIVED_FITNESS) <= config.breathing().resonanceFitnessAtMost();
    }

    /** Takes only what may show in "Your style", so need and anxiety can't reach it (D-55). */
    static List<StyleLine> styleLines(@Nullable Style directness, @Nullable Style social, List<FocusArea> focusAreas) {
        List<StyleLine> lines = new ArrayList<>();
        if (directness == Style.STRUCTURED) {
            lines.add(StyleLine.CLEAR_PLAN);
        } else if (directness == Style.UNDERSTANDING) {
            lines.add(StyleLine.ROOM_TO_CHOOSE);
        }
        boolean move = focusAreas.contains(FocusArea.MOVE);
        boolean connect = focusAreas.contains(FocusArea.CONNECT);
        if (move || connect) {
            lines.add(move && connect ? StyleLine.MOVE_AND_CONNECT : move ? StyleLine.MOVE : StyleLine.CONNECT);
        }
        if (social == Style.LIVELY) {
            lines.add(StyleLine.OUTGOING);
        } else if (social == Style.QUIET) {
            lines.add(StyleLine.QUIET_TIME);
        }
        return lines.isEmpty() ? List.of(StyleLine.NEUTRAL) : lines;
    }

    private static List<WhyLine> whyLines(Plan plan, List<FocusArea> focusAreas, boolean fitsTheirTime) {
        List<WhyLine> lines = new ArrayList<>();
        if (plan == Plan.CALM) {
            lines.add(WhyLine.PROGRAMME);
        }
        focusAreas.forEach(area -> lines.add(switch (area) {
            case MOVE -> WhyLine.MOVE;
            case CONNECT -> WhyLine.CONNECT;
            case CALM -> WhyLine.CALM;
        }));
        if (fitsTheirTime) {
            lines.add(WhyLine.TIME);
        }
        lines.add(WhyLine.YOUR_CHOICE);
        return lines;
    }

    private static boolean atLeast(@Nullable BigDecimal value, int limit) {
        return value != null && value.compareTo(BigDecimal.valueOf(limit)) >= 0;
    }

    private static int count(boolean... conditions) {
        int met = 0;
        for (boolean condition : conditions) {
            met += condition ? 1 : 0;
        }
        return met;
    }

    private static Map<String, Object> scores(Inputs in, ScoreKey... keys) {
        Map<String, Object> looked = new LinkedHashMap<>();
        for (ScoreKey key : keys) {
            looked.put(name(key), in.scoreIfAsked(key));
        }
        return looked;
    }

    private static Map<String, Object> inputs(Object... namesAndValues) {
        Map<String, Object> looked = new LinkedHashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            looked.put((String) namesAndValues[i], namesAndValues[i + 1]);
        }
        return looked;
    }

    private static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private static String names(List<? extends Enum<?>> values) {
        return String.join(", ", values.stream().map(AllocationRules::name).toList());
    }
}
