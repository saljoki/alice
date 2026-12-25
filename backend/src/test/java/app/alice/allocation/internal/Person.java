package app.alice.allocation.internal;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

import app.alice.assessment.ScoreKey;
import app.alice.config.ConfigFiles;
import app.alice.config.Release;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static app.alice.assessment.ScoreKey.*;

/** A made-up person in the middle of every scale, so that a test only names what matters to it. */
record Person(Map<ScoreKey, Integer> scores, int daysPerWeek, int minutesPerDay, @Nullable Boolean willing,
        @Nullable BigDecimal bmi, boolean calmOffered, boolean addOnsOffered, @Nullable Double dailyStress,
        @Nullable Double dailyStressBefore) {

    static final ConfigFiles FILES = new AnnotationConfigApplicationContext(ConfigFiles.class).getBean(ConfigFiles.class);

    static Person average() {
        Map<ScoreKey, Integer> scores = new EnumMap<>(ScoreKey.class);
        scores.putAll(Map.of(PSS10, 10, STICSA_STATE, 30, STICSA_TRAIT, 30, ACTIVE_DAYS, 4, LONELINESS, 4, PERCEIVED_FITNESS, 5));
        for (ScoreKey trait : new ScoreKey[] {EXTRAVERSION, AGREEABLENESS, CONSCIENTIOUSNESS, NEUROTICISM, OPENNESS}) {
            scores.put(trait, 12);
        }
        for (ScoreKey scale : new ScoreKey[] {AUTONOMY, ENVIRONMENTAL_MASTERY, PERSONAL_GROWTH, POSITIVE_RELATIONS,
                PURPOSE_IN_LIFE, SELF_ACCEPTANCE}) {
            scores.put(scale, 28);
        }
        return new Person(scores, 5, 30, null, null, false, false, null, null);
    }

    Person with(ScoreKey key, int value) {
        Map<ScoreKey, Integer> changed = new EnumMap<>(scores);
        changed.put(key, value);
        return new Person(changed, daysPerWeek, minutesPerDay, willing, bmi, calmOffered, addOnsOffered, dailyStress,
                dailyStressBefore);
    }

    Person withTime(int days, int minutes) {
        return new Person(scores, days, minutes, willing, bmi, calmOffered, addOnsOffered, dailyStress, dailyStressBefore);
    }

    Person withBmi(@Nullable String value) {
        return new Person(scores, daysPerWeek, minutesPerDay, willing, value == null ? null : new BigDecimal(value),
                calmOffered, addOnsOffered, dailyStress, dailyStressBefore);
    }

    Person withDailyStress(@Nullable Double before, @Nullable Double now) {
        return new Person(scores, daysPerWeek, minutesPerDay, willing, bmi, calmOffered, addOnsOffered, now, before);
    }

    Person willing(@Nullable Boolean value) {
        return new Person(scores, daysPerWeek, minutesPerDay, value, bmi, calmOffered, addOnsOffered, dailyStress,
                dailyStressBefore);
    }

    Person whenEverythingIsOffered() {
        return new Person(scores, daysPerWeek, minutesPerDay, willing, bmi, true, true, dailyStress, dailyStressBefore);
    }

    /** Elevated need and suited to structure: the Calm Programme fits. */
    static Person suitedToCalm() {
        return average().with(PSS10, 30).with(CONSCIENTIOUSNESS, 16).willing(true).whenEverythingIsOffered();
    }

    Inputs inputs() {
        return new Inputs(scores, daysPerWeek, minutesPerDay, willing, bmi,
                new Release.Offered(calmOffered, addOnsOffered, false), dailyStress, dailyStressBefore);
    }
}
