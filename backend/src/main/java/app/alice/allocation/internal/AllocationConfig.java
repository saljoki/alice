package app.alice.allocation.internal;

import java.util.List;
import java.util.Objects;

/** {@code config/allocation.yaml}: the numbers behind the rules. Refuses values outside the scale they belong to. */
record AllocationConfig(NeedBand needBand, StructureFit structureFit, GentlerPace gentlerPace, FocusAreas focusArea,
        AddOn addOn, Reallocation reallocation, StartToRun startToRun, Journalling journalling, Breathing breathing,
        Imagery imagery, ChairMovement chairMovement, ShorterMeditations shorterMeditations,
        TimeCommitment timeCommitment, CatalogueConditions catalogueConditions) {

    enum Status {
        DRAFT, APPROVED
    }

    AllocationConfig {
        for (Object section : new Object[] {needBand, structureFit, gentlerPace, focusArea, addOn, reallocation, startToRun,
                journalling, breathing, imagery, chairMovement, shorterMeditations, timeCommitment, catalogueConditions}) {
            Objects.requireNonNull(section, "allocation.yaml lacks a section");
        }
    }

    record NeedBand(Status status, List<String> evidence, int moderatePerceivedStressAtLeast,
            int elevatedPerceivedStressAtLeast, int elevatedStateAnxietyAtLeast) {
        NeedBand {
            checkSource(status, evidence);
            checkWithin(1, 40, moderatePerceivedStressAtLeast, elevatedPerceivedStressAtLeast);
            checkWithin(21, 84, elevatedStateAnxietyAtLeast);
            if (moderatePerceivedStressAtLeast >= elevatedPerceivedStressAtLeast) {
                throw new IllegalArgumentException("The moderate band must start below the elevated band");
            }
        }
    }

    record StructureFit(Status status, List<String> evidence, int conscientiousnessAtLeast) {
        StructureFit {
            checkSource(status, evidence);
            checkWithin(4, 20, conscientiousnessAtLeast);
        }
    }

    record GentlerPace(Status status, List<String> evidence, int neuroticismAtLeast, int traitAnxietyAtLeast) {
        GentlerPace {
            checkSource(status, evidence);
            checkWithin(4, 20, neuroticismAtLeast);
            checkWithin(21, 84, traitAnxietyAtLeast);
        }
    }

    record FocusAreas(Status status, List<String> evidence, int moveActiveDaysAtMost, int connectLonelinessAtLeast,
            int connectPositiveRelationsAtMost) {
        FocusAreas {
            checkSource(status, evidence);
            checkWithin(0, 7, moveActiveDaysAtMost);
            checkWithin(3, 9, connectLonelinessAtLeast);
            checkWithin(7, 42, connectPositiveRelationsAtMost);
        }
    }

    record AddOn(Status status, List<String> evidence, int lifeAreaAtLeast, Schedule standard, Schedule gentler) {
        AddOn {
            checkSource(status, evidence);
            checkWithin(0, 10, lifeAreaAtLeast);
            Objects.requireNonNull(standard);
            Objects.requireNonNull(gentler);
        }
    }

    record Schedule(int sessionsPerWeek, int weeks) {
        Schedule {
            checkWithin(1, 7, sessionsPerWeek);
            checkWithin(1, 12, weeks);
        }
    }

    record Reallocation(Status status, List<String> evidence, int perceivedStressChangeAtLeast,
            double dailyStressChangeAtLeast, int dailyStressDays, int waitDaysAfterDecline) {
        Reallocation {
            checkSource(status, evidence);
            checkWithin(1, 40, perceivedStressChangeAtLeast);
            checkWithin(1, 10, dailyStressChangeAtLeast);
            checkWithin(1, 90, dailyStressDays, waitDaysAfterDecline);
        }
    }

    record StartToRun(Status status, List<String> evidence, int walkBmiAtLeast, int walkFitnessAtMost,
            int shortDistanceFitnessAtMost, int shortDistanceActiveDaysAtMost, int daysPerWeekAtLeast,
            int minutesPerDayAtLeast) {
        StartToRun {
            checkSource(status, evidence);
            checkWithin(10, 60, walkBmiAtLeast);
            checkWithin(1, 7, walkFitnessAtMost, shortDistanceFitnessAtMost, daysPerWeekAtLeast);
            checkWithin(0, 7, shortDistanceActiveDaysAtMost);
            checkWithin(15, 120, minutesPerDayAtLeast);
        }
    }

    record Journalling(Status status, List<String> evidence, int expressiveOpennessAtLeast, int expressiveNeuroticismAtMost,
            int gratitudeNeuroticismAtLeast, int gratitudePositiveRelationsAtMost, int gratitudeSelfAcceptanceAtMost,
            int bestSelfPurposeAtMost, int bestSelfGrowthAtMost, int bestSelfFavouredConscientiousnessAtLeast,
            int briefConscientiousnessAtMost, int briefOpennessAtMost) {
        Journalling {
            checkSource(status, evidence);
            checkWithin(4, 20, expressiveOpennessAtLeast, expressiveNeuroticismAtMost, gratitudeNeuroticismAtLeast,
                    bestSelfFavouredConscientiousnessAtLeast, briefConscientiousnessAtMost, briefOpennessAtMost);
            checkWithin(7, 42, gratitudePositiveRelationsAtMost, gratitudeSelfAcceptanceAtMost, bestSelfPurposeAtMost,
                    bestSelfGrowthAtMost);
        }
    }

    record Breathing(Status status, List<String> evidence, int boxStateAnxietyAtLeast, int boxTraitAnxietyAtLeast,
            int resonanceFitnessAtMost) {
        Breathing {
            checkSource(status, evidence);
            checkWithin(21, 84, boxStateAnxietyAtLeast, boxTraitAnxietyAtLeast);
            checkWithin(1, 7, resonanceFitnessAtMost);
        }
    }

    record Imagery(Status status, List<String> evidence, int imageryAtLeast) {
        Imagery {
            checkSource(status, evidence);
            checkWithin(16, 80, imageryAtLeast);
        }
    }

    record ChairMovement(Status status, List<String> evidence, int fitnessAtMost, int bmiAtLeast) {
        ChairMovement {
            checkSource(status, evidence);
            checkWithin(1, 7, fitnessAtMost);
            checkWithin(10, 60, bmiAtLeast);
        }
    }

    record ShorterMeditations(Status status, List<String> evidence, int traitAnxietyAtLeast) {
        ShorterMeditations {
            checkSource(status, evidence);
            checkWithin(21, 84, traitAnxietyAtLeast);
        }
    }

    record TimeCommitment(Status status, List<String> evidence, int flexibleSessionsAtMost, int calmStandardSessions,
            int calmGentlerSessions, int gentlerDaysAtMost, int shortestVersionsBelowMinutes,
            int extendedPracticeMinutesAtLeast, WhenNotGiven whenNotGiven) {
        TimeCommitment {
            checkSource(status, evidence);
            checkWithin(1, 7, flexibleSessionsAtMost, calmStandardSessions, calmGentlerSessions, gentlerDaysAtMost);
            checkWithin(15, 120, shortestVersionsBelowMinutes, extendedPracticeMinutesAtLeast);
            Objects.requireNonNull(whenNotGiven);
            if (calmGentlerSessions > calmStandardSessions) {
                throw new IllegalArgumentException("The gentler pace can't have more sessions than the standard pace");
            }
        }
    }

    record WhenNotGiven(int daysPerWeek, int minutesPerDay) {
        WhenNotGiven {
            checkWithin(1, 7, daysPerWeek);
            checkWithin(15, 120, minutesPerDay);
        }
    }

    record CatalogueConditions(Status status, List<String> evidence, int lowConscientiousnessAtMost,
            int lowSelfAcceptanceAtMost, double highDailyStressAtLeast) {
        CatalogueConditions {
            checkSource(status, evidence);
            checkWithin(4, 20, lowConscientiousnessAtMost);
            checkWithin(7, 42, lowSelfAcceptanceAtMost);
            checkWithin(0, 10, highDailyStressAtLeast);
        }
    }

    /** Principle P1: each rule names its evidence, or an empty list where the specification gives none. */
    static void checkSource(Status status, List<String> evidence) {
        Objects.requireNonNull(status, "status is missing");
        for (String id : Objects.requireNonNull(evidence, "evidence is missing")) {
            if (!id.matches("E\\d\\d")) {
                throw new IllegalArgumentException("Not an evidence ID: " + id);
            }
        }
    }

    private static void checkWithin(double lowest, double highest, double... values) {
        for (double value : values) {
            if (value < lowest || value > highest) {
                throw new IllegalArgumentException("%s is not between %s and %s".formatted(value, lowest, highest));
            }
        }
    }
}
