package app.alice.allocation.internal;

import java.util.List;
import java.util.Map;
import java.util.Set;

import app.alice.allocation.Allocation.Breathing;
import app.alice.allocation.Allocation.Condition;
import app.alice.allocation.Allocation.Journalling;
import app.alice.allocation.Allocation.LifeArea;
import app.alice.allocation.Allocation.Need;
import org.jspecify.annotations.Nullable;

/** What the rules made of one set of inputs. */
record Decision(Result result, List<FiredRule> rules) {

    /**
     * @param structureSuited      R04
     * @param addOnAreas           every life area over the threshold, highest rated first
     * @param addOnFirst           the area to offer first, or several when they are rated equally and the user chooses (R11)
     * @param addOnSchedule        null when there is nothing to offer (R22)
     * @param extendedPractice     whether to suggest it by default (R21, R23)
     * @param shortestVersionsOnly little time per day (R23)
     * @param startToRun           logged only: Start to Run isn't offered yet (R13)
     */
    record Result(Need need, boolean structureSuited, PlanChoice recommended, int sessionsPerWeek, int minutesPerDay,
            List<LifeArea> addOnAreas, List<LifeArea> addOnFirst, AllocationConfig.@Nullable Schedule addOnSchedule,
            List<Journalling> journalling, Breathing breathing, boolean imagery, boolean chairMovement,
            boolean shorterMeditations, boolean extendedPractice, boolean shortestVersionsOnly, StartToRun startToRun,
            Set<Condition> recommendedFor, ToneProfile tone, List<StyleLine> style, List<WhyLine> why) {
    }

    enum StartToRun {
        RUN_3K, RUN_5K, WALK_3K, WALK_5K,
        /** Not enough time for the programme (R23). */
        JUST_WALK
    }

    /** One rule that applied, with the values it looked at. For the decision log, never for the user. */
    record FiredRule(String rule, Map<String, Object> inputs, String outcome) {
    }

    /** "Your style" lines (D-55). The wording is in texts.yaml. */
    enum StyleLine {
        CLEAR_PLAN, ROOM_TO_CHOOSE, MOVE, CONNECT, MOVE_AND_CONNECT, OUTGOING, QUIET_TIME, NEUTRAL
    }

    /** "Why this plan" lines. The wording is in texts.yaml. */
    enum WhyLine {
        MOVE, CONNECT, CALM, PROGRAMME, TIME, LATEST_ANSWERS, YOUR_CHOICE
    }
}
