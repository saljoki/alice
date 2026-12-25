package app.alice.allocation.internal;

import java.util.List;
import java.util.Map;
import java.util.Set;

import app.alice.allocation.Allocation.Breathing;
import app.alice.allocation.Allocation.Condition;
import app.alice.allocation.Allocation.Journalling;
import app.alice.allocation.Allocation.LifeArea;

/** What the rules made of one set of inputs. */
record Decision(Result result, List<FiredRule> rules) {

    /**
     * @param addOnAreas every life area over the threshold, highest rated first
     * @param addOnFirst the area to offer first, or several when they are rated equally and the user chooses (R11)
     */
    record Result(Need need, PlanChoice recommended, int sessionsPerWeek, int minutesPerDay, List<LifeArea> addOnAreas,
            List<LifeArea> addOnFirst, List<Journalling> journalling, Breathing breathing, boolean imagery,
            boolean chairMovement, boolean shorterMeditations, Set<Condition> recommendedFor,
            ToneProfile tone, List<StyleLine> style, List<WhyLine> why) {
    }

    /** How much support someone may need (R01 to R03). It stays inside this module (D-45, D-55). */
    enum Need {
        LOW, MODERATE, ELEVATED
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
