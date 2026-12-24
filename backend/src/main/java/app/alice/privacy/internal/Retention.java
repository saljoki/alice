package app.alice.privacy.internal;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;

/** {@code retention.yaml}: every table of both schemas, and how long each kind of data is kept. */
record Retention(String status, Limits limits, List<Table> tables) {

    Retention {
        tables = List.copyOf(tables);
        Set<String> names = new HashSet<>();
        for (Table table : tables) {
            if (!names.add(table.schema() + "." + table.name())) {
                throw new IllegalArgumentException("retention.yaml lists " + table.name() + " twice");
            }
        }
    }

    List<Table> tables(Schema schema) {
        return tables.stream().filter(table -> table.schema() == schema).toList();
    }

    Optional<Table> table(String name) {
        return tables.stream().filter(table -> table.name().equals(name)).findFirst();
    }

    enum Schema {
        SERVICE, IDENTITY
    }

    enum Sensitivity {
        NONE, PERSONAL, HEALTH
    }

    enum Basis {
        NONE, CONTRACT, EXPLICIT_CONSENT, LEGAL_OBLIGATION
    }

    record Limits(Period inactiveAfter, Period inactivityNotice, Period proofKeptAfterDeletion) {

        Limits {
            List.of(inactiveAfter, inactivityNotice, proofKeptAfterDeletion).forEach(Retention::requirePositive);
        }
    }

    /**
     * @param keep            {@code account_life}, {@code unlimited} or an ISO-8601 period
     * @param outlivesAccount kept for {@link Limits#proofKeptAfterDeletion()} after the account is deleted
     */
    record Table(String name, Schema schema, String purpose, Sensitivity sensitivity, Basis basis, String keep, String then,
            @Nullable Boolean outlivesAccount) {

        Table {
            outlivesAccount = Boolean.TRUE.equals(outlivesAccount);
            // The name goes into SQL, so nothing but a plain name is allowed.
            if (name == null || !name.matches("[a-z][a-z0-9_]*")) {
                throw new IllegalArgumentException("Not a table name: " + name);
            }
            if (schema == null || sensitivity == null || basis == null || !StringUtils.hasText(purpose)
                    || !StringUtils.hasText(keep) || !StringUtils.hasText(then)) {
                throw new IllegalArgumentException("retention.yaml: " + name + " needs schema, purpose, sensitivity, basis, "
                        + "keep and then");
            }
            boolean personal = sensitivity != Sensitivity.NONE;
            if (personal != (basis != Basis.NONE)) {
                throw new IllegalArgumentException(name + ": personal data needs a lawful basis, and only personal data does");
            }
            if (personal && keep.equals("unlimited")) {
                throw new IllegalArgumentException(name + ": personal data can't be kept without a limit");
            }
            if (!keep.equals("unlimited") && !keep.equals("account_life")) {
                requirePositive(Period.parse(keep));
            }
        }

        /** Empty when the table is kept as long as the account, or for good. */
        Optional<Period> period() {
            return keep.startsWith("P") ? Optional.of(Period.parse(keep)) : Optional.empty();
        }
    }

    /** The start of the UTC day this long ago. Whole days, so that a job started a minute late changes nothing. */
    static Instant ago(Period period, Instant now) {
        return LocalDate.ofInstant(now, ZoneOffset.UTC).minus(period).atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    private static void requirePositive(Period period) {
        if (period.isNegative() || period.isZero()) {
            throw new IllegalArgumentException("Not a period to keep data for: " + period);
        }
    }
}
