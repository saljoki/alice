package app.alice.common;

import java.time.Instant;

/**
 * Removes one table's rows once they reach the end of their period in {@code config/retention.yaml}. Every table with a
 * period needs exactly one. Implement it as a component in the {@code internal} package of the module that owns the table.
 */
public interface Purge {

    String table();

    /**
     * Deletes everything older than the limit, or first condenses it when {@code retention.yaml} says so. Do both in
     * one transaction, and condense only complete weeks or days, so that a repeat changes nothing.
     */
    void purgeBefore(Instant limit);
}
