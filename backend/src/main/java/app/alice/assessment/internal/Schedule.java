package app.alice.assessment.internal;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import app.alice.assessment.Assessments.Occasion;
import app.alice.config.Release;
import org.jspecify.annotations.Nullable;

/** Works out what to ask a user on a given day (D-42, D-52). */
final class Schedule {

    /**
     * @param clockStartedOn null until onboarding is finished
     * @param finished       number of the last finished occasion, or null
     */
    record Progress(@Nullable LocalDate clockStartedOn, @Nullable Integer finished) {
    }

    /** The latest time a user completed one questionnaire. */
    record Completion(int occasion, LocalDate on) {
    }

    record Step(String questionnaire, boolean done) {
    }

    /** @param number 0 onboarding, 1 week 4, 2 week 8, 3 and up monthly */
    record Due(int number, Occasion occasion, List<Step> steps) {

        boolean asks(String questionnaire) {
            return steps.stream().anyMatch(step -> step.questionnaire().equals(questionnaire) && !step.done());
        }

        Optional<String> next() {
            return steps.stream().filter(step -> !step.done()).map(Step::questionnaire).findFirst();
        }
    }

    private final AssessmentSettings settings;
    private final Release.Offered offered;

    Schedule(AssessmentSettings settings, Release.Offered offered) {
        this.settings = settings;
        this.offered = offered;
    }

    /** True if this release asks the questionnaire on any occasion. */
    boolean everAsks(String questionnaire) {
        return settings.occasions().values().stream().flatMap(List::stream)
                .anyMatch(entry -> entry.id().equals(questionnaire) && entry.isAsked(offered));
    }

    /**
     * The occasion that is open and has something left to ask. A missed occasion isn't caught up on: the next one
     * takes its place.
     */
    Optional<Due> due(Progress progress, Map<String, Completion> latest, LocalDate today) {
        int number = progress.clockStartedOn() == null ? 0
                : (int) (ChronoUnit.DAYS.between(progress.clockStartedOn(), today) / settings.daysBetweenOccasions());
        if (progress.finished() != null && number <= progress.finished()) {
            return Optional.empty();
        }
        Due due = occasion(number, latest, today);
        return due.next().isEmpty() ? Optional.empty() : Optional.of(due);
    }

    Due occasion(int number, Map<String, Completion> latest, LocalDate today) {
        Occasion occasion = switch (number) {
            case 0 -> Occasion.ONBOARDING;
            case 1 -> Occasion.WEEK_4;
            case 2 -> Occasion.WEEK_8;
            default -> Occasion.MONTHLY;
        };
        List<Step> steps = settings.occasions().get(occasion).stream()
                .filter(entry -> entry.isAsked(offered) && !isBehindThem(entry, number, latest.get(entry.id())))
                .map(entry -> new Step(entry.id(), isDone(entry, number, latest.get(entry.id()), today)))
                .toList();
        return new Due(number, occasion, steps);
    }

    private static boolean isBehindThem(AssessmentSettings.Entry entry, int number, @Nullable Completion last) {
        return Boolean.TRUE.equals(entry.once()) && last != null && last.occasion() < number;
    }

    private boolean isDone(AssessmentSettings.Entry entry, int number, @Nullable Completion last, LocalDate today) {
        if (last == null) {
            return false;
        }
        long age = ChronoUnit.DAYS.between(last.on(), today);
        Integer reuse = settings.reuseForDays().get(entry.id());
        if (reuse != null) {
            return age < reuse;
        }
        // Later than this occasion only after travelling west, when yesterday comes back.
        return last.occasion() >= number && (entry.askAgainAfterDays() == null || age <= entry.askAgainAfterDays());
    }
}
