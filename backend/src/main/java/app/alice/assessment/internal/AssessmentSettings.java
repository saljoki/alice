package app.alice.assessment.internal;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import app.alice.assessment.Assessments.Occasion;
import app.alice.config.Release;
import org.jspecify.annotations.Nullable;

/** {@code config/assessment.yaml} */
record AssessmentSettings(String status, int resumeWithinHours, int daysBetweenOccasions, Map<String, Integer> reuseForDays,
        Map<Occasion, List<Entry>> occasions) {

    static final String SAFETY_QUESTION = "safety_question";
    /** The first one starts the clock (D-52). */
    static final String PSS10 = "pss10";
    /** Its questions cover the past month. */
    private static final int PSS10_RECALL_DAYS = 28;

    enum Offer {
        CALM_PROGRAMME, ADD_ONS, FULL_PROFILE
    }

    /** @param once skipped when the user answered it on an earlier occasion */
    record Entry(String id, @Nullable List<Offer> offeredWith, @Nullable Integer askAgainAfterDays, @Nullable Boolean once) {

        boolean isAsked(Release.Offered offered) {
            return offeredWith == null || offeredWith.stream().anyMatch(offer -> switch (offer) {
                case CALM_PROGRAMME -> offered.calmProgramme();
                case ADD_ONS -> offered.addOns();
                case FULL_PROFILE -> offered.fullProfile();
            });
        }
    }

    AssessmentSettings {
        require(resumeWithinHours > 0 && daysBetweenOccasions > 0, "a duration must be positive");
        require(occasions.keySet().equals(EnumSet.allOf(Occasion.class)), "an occasion is missing");
        require(occasions.values().stream().allMatch(entries -> entries.stream().map(Entry::id).distinct().count() == entries.size()),
                "a questionnaire is listed twice");
        require(reuseForDays.getOrDefault(PSS10, 0) >= PSS10_RECALL_DAYS, "the PSS-10 may not be asked twice in 28 days");
        require(Stream.of(PSS10, SAFETY_QUESTION).allMatch(id -> occasions.get(Occasion.ONBOARDING).stream()
                .anyMatch(entry -> entry.id().equals(id) && entry.offeredWith() == null)),
                "onboarding must always ask the PSS-10 and the safety question");
    }

    private static void require(boolean condition, String problem) {
        if (!condition) {
            throw new IllegalArgumentException("assessment.yaml: " + problem);
        }
    }
}
