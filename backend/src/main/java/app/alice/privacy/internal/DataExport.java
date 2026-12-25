package app.alice.privacy.internal;

import java.time.Clock;
import java.time.Instant;
import java.time.Period;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import app.alice.common.PersonalData;
import app.alice.privacy.internal.Retention.Table;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A user's copy of everything held about them (D-64). The explanations come from {@code retention.yaml}. */
@Service
class DataExport {

    private static final String ABOUT = "This is everything Alice holds about you. It includes scores and other details "
            + "that the app doesn't show. They describe your answers at one moment and are not a diagnosis. Journal text "
            + "isn't here, because it never leaves your own device. Times are in UTC.";

    private final List<PersonalData> modules;
    private final Retention retention;
    private final Clock clock;

    DataExport(List<PersonalData> modules, Retention retention, Clock clock) {
        this.modules = modules.stream().sorted(Comparator.comparing(PersonalData::section)).toList();
        this.retention = retention;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Export create(UUID userId) {
        return new Export(clock.instant(), ABOUT, modules.stream().map(module -> new Section(module.section(),
                explain(module), module.export(userId))).toList());
    }

    private List<Explanation> explain(PersonalData module) {
        return module.tables().stream().sorted().flatMap(name -> retention.table(name).stream())
                .map(table -> new Explanation(table.purpose(), table.basis(),
                        keptFor(table, retention.limits().proofKeptAfterDeletion()), table.then())).toList();
    }

    static String keptFor(Table table, Period proofKeptAfterDeletion) {
        String kept = table.period().map(DataExport::inWords).orElse("As long as you have an account");
        return table.outlivesAccount() ? kept + ", and %d years after".formatted(proofKeptAfterDeletion.getYears()) : kept;
    }

    private static String inWords(Period period) {
        long months = period.toTotalMonths();
        long number = months > 0 ? months : period.getDays();
        return number + (months > 0 ? " month" : " day") + (number == 1 ? "" : "s");
    }

    record Export(Instant createdAt, String about, List<Section> sections) {
    }

    record Section(String name, List<Explanation> about, Object data) {
    }

    record Explanation(String what, Retention.Basis lawfulBasis, String keptFor, String then) {
    }
}
