package app.alice.plan;

import java.util.List;
import java.util.Set;

import app.alice.allocation.Allocation;

/**
 * One activity from the catalogue.
 *
 * @param pillars  one or two. A walking meditation is both Move and Calm
 * @param versions at least one, shortest first
 * @param offeredIn where it can appear
 */
public record Activity(String id, String name, String description, List<Pillar> pillars, Kind kind, Set<OfferedIn> offeredIn,
        Set<Allocation.Condition> recommendedFor, List<Version> versions, List<String> evidence, Status status) {

    public enum Pillar {
        MOVE, CONNECT, CALM
    }

    public enum Kind {
        /** Guided steps, with a recording once there is one. */
        GUIDED,
        /** An animated breathing rhythm. */
        BREATHING,
        /** Writing. The text never leaves the device. */
        JOURNAL,
        /** Something done away from the screen, such as a walk. */
        AWAY,
        /** A short piece to read. */
        LEARN
    }

    public enum OfferedIn {
        FLEXIBLE_PLAN, CALM_PROGRAMME, ADD_ON, SOS
    }

    /** Only approved content may reach real users. The release gate checks this. */
    public enum Status {
        DRAFT, APPROVED
    }

    /**
     * @param id          unique within the activity, for example {@code short}, {@code phrases} or {@code chair}
     * @param minutes     true length, always shown to the user. For user-chosen lengths, a suggestion
     * @param steps       the script, as short paragraphs
     * @param prompts     questions for a journal activity
     * @param rhythm      phases of one breath for a breathing activity
     */
    public record Version(String id, int minutes, boolean eyesOpen, boolean imagery, boolean chair, List<String> steps,
            List<String> prompts, List<Phase> rhythm) {
    }

    /** @param kind what the animation does. The label is only for reading */
    public record Phase(Breath kind, String label, double seconds) {

        public enum Breath {
            IN, HOLD, OUT
        }
    }
}
