package app.alice.plan.internal;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import app.alice.allocation.Allocation;
import app.alice.allocation.Allocation.Breathing;
import app.alice.allocation.Allocation.Condition;
import app.alice.allocation.Allocation.FocusArea;
import app.alice.allocation.Allocation.Journalling;
import app.alice.config.ConfigFiles;
import app.alice.plan.Activity.OfferedIn;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

/** The real config, and allocations to try it with. */
final class TestPlan {

    static final ConfigFiles FILES = new AnnotationConfigApplicationContext(ConfigFiles.class).getBean(ConfigFiles.class);
    static final Catalogue CATALOGUE = new Catalogue(FILES);
    static final PlanConfig CONFIG = FILES.load("plan.yaml", PlanConfig.class);
    static final WeekGenerator GENERATOR = new WeekGenerator(CONFIG, CATALOGUE.offeredIn(OfferedIn.FLEXIBLE_PLAN));

    private TestPlan() {
    }

    static Allocation flexible(FocusArea... focusAreas) {
        return allocation(Allocation.Plan.FLEXIBLE, List.of(focusAreas), Breathing.CYCLIC_SIGHING, List.of(Journalling.BRIEF_PROMPTED),
                false, Set.of(), Instant.parse("2026-01-05T09:00:00Z"));
    }

    static Allocation allocation(Allocation.Plan plan, List<FocusArea> focusAreas, Breathing breathing, List<Journalling> journalling,
            boolean shorterMeditations, Set<Condition> recommendedFor, Instant acceptedAt) {
        return new Allocation(UUID.randomUUID(), Allocation.Need.LOW, plan, Allocation.Pace.STANDARD, focusAreas, breathing, journalling,
                shorterMeditations, false, false, recommendedFor, List.of(), 3, 30, "test", acceptedAt, acceptedAt);
    }
}
