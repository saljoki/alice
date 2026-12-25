package app.alice.allocation;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * What the rules decided for one user, after any changes the user made.
 *
 * @param focusAreas    one or two, in the order Move, Connect, Calm
 * @param journalling   one type, or several when the user should choose (R17)
 * @param shorterMeditations higher trait anxiety: shorter versions that work with eyes open (R21)
 * @param imagery       false until the imagery questionnaire says otherwise (R19)
 * @param chairMovement chair-based mindful movement (R20)
 * @param recommendedFor profile conditions met, named as in the catalogue's {@code recommendedFor}
 * @param addOnAreas    life areas rated high enough for an add-on, highest first. A tie means the user chooses
 */
public record Allocation(UUID id, Need need, Plan plan, Pace pace, List<FocusArea> focusAreas, Breathing breathing,
        List<Journalling> journalling, boolean shorterMeditations, boolean imagery, boolean chairMovement,
        Set<Condition> recommendedFor, List<LifeArea> addOnAreas, int sessionsPerWeek, int minutesPerDay,
        String releaseId, Instant decidedAt, @Nullable Instant acceptedAt) {

    public enum Need {
        LOW, MODERATE, ELEVATED
    }

    public enum Plan {
        /** The user declined a plan and keeps the check-in, SOS and help. */
        CORE_ONLY, FLEXIBLE, CALM
    }

    public enum Pace {
        STANDARD, GENTLER
    }

    public enum FocusArea {
        MOVE, CONNECT, CALM
    }

    public enum Breathing {
        BOX, RESONANCE, CYCLIC_SIGHING
    }

    public enum Journalling {
        EXPRESSIVE, GRATITUDE, BEST_POSSIBLE_SELF, BRIEF_PROMPTED
    }

    public enum LifeArea {
        MONEY, WORK, UNCERTAINTY, HEALTH, OTHER
    }

    /** Profile conditions that the content catalogue refers to. */
    public enum Condition {
        LOW_ACTIVITY, LONELY, LOW_POSITIVE_RELATIONS, HIGHER_ANXIETY, LOWER_FITNESS, LOW_CONSCIENTIOUSNESS,
        LOW_OPENNESS, LOW_SELF_ACCEPTANCE, HIGH_DAILY_STRESS
    }
}
