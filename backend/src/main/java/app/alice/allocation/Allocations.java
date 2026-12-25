package app.alice.allocation;

import java.util.Optional;
import java.util.UUID;

public interface Allocations {

    /** The plan in force. Empty until the user has accepted or declined the first recommendation. */
    Optional<Allocation> current(UUID userId);

    /** Published inside the transaction in which the user accepts, changes or declines a plan, or changes their time. */
    record PlanChanged(UUID userId, Allocation allocation) {
    }
}
