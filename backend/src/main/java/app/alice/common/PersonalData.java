package app.alice.common;

import java.util.Set;
import java.util.UUID;

/** One module's personal data. Implement it as a component in the module's own {@code internal} package. */
public interface PersonalData {

    /** Every table this module stores, each of which must also be in {@code config/retention.yaml}. */
    Set<String> tables();

    /** The section name in the user's export, for example {@code checkins}. */
    String section();

    /** Everything held about the user, in plain terms. Must be serialisable to JSON. */
    Object export(UUID userId);

    /** Deletes every row about the user, except in tables marked {@code outlivesAccount}. Must be safe to repeat. */
    void delete(UUID userId);
}
