package app.alice.privacy.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import app.alice.BackendTest;
import app.alice.common.PersonalData;
import app.alice.common.Purge;
import app.alice.privacy.internal.Retention.Schema;
import app.alice.privacy.internal.Retention.Sensitivity;
import app.alice.privacy.internal.Retention.Table;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Compares the real databases with {@code config/retention.yaml} (M0-9). The messages say what to add and where. */
@BackendTest
class RetentionRegistryTest {

    /** Module identity adds these two components. Then this must become {@code Set.of()}. */
    private static final Set<String> NOT_COVERED_YET = Set.of();

    @Autowired
    ApplicationContext context;

    @Autowired
    JdbcClient service;

    @Autowired
    Retention retention;

    @Autowired
    List<PersonalData> modules;

    @Autowired
    ObjectProvider<Purge> purges;

    @Test
    void everyTableIsListedAndEveryListedTableExists() {
        assertThat(differences(Schema.SERVICE, tablesOf(service))).as("service schema").isEmpty();
        assertThat(differences(Schema.IDENTITY, tablesOf(identity()))).as("identity schema").isEmpty();
    }

    @Test
    void everyTableAboutUsersIsCoveredByAPersonalDataComponent() {
        Set<String> covered = new TreeSet<>();
        modules.forEach(module -> covered.addAll(module.tables()));

        Set<String> uncovered = new TreeSet<>();
        uncovered.addAll(tablesWithUserId(service));
        uncovered.addAll(tablesWithUserId(identity()));
        retention.tables().stream().filter(table -> table.sensitivity() != Sensitivity.NONE).map(Table::name)
                .forEach(uncovered::add);
        uncovered.removeAll(covered);

        assertThat(uncovered).as("""
                Tables with personal data that nobody exports or deletes. In the internal package of the module that owns
                the table, add its name to tables() of the component that implements common.PersonalData, and handle it in
                export() and delete(). If a table named here is covered by now, remove it from NOT_COVERED_YET""")
                .isEqualTo(NOT_COVERED_YET);
        assertThat(covered).as("tables() names a table that config/retention.yaml doesn't list")
                .allMatch(name -> retention.table(name).isPresent());
    }

    @Test
    void sectionNamesInTheExportAreUnique() {
        assertThat(modules).extracting(PersonalData::section).doesNotHaveDuplicates();
    }

    @Test
    void everyTableWithALimitHasExactlyOnePurge() {
        assertThat(purges.stream()).extracting(Purge::table).as("""
                In the internal package of the module that owns the table, add a component that implements common.Purge. \
                Actual: tables of the Purge components. Expected: tables with a period under "keep" in config/retention.yaml""")
                .containsExactlyInAnyOrderElementsOf(retention.tables().stream()
                        .filter(table -> table.period().isPresent()).map(Table::name).toList());
    }

    private List<String> differences(Schema schema, List<String> existing) {
        List<String> listed = retention.tables(schema).stream().map(Table::name).toList();
        List<String> problems = new ArrayList<>();
        existing.stream().filter(name -> !listed.contains(name)).map(name -> """
                Table %s isn't listed. Add it to config/retention.yaml:
                  - name: %s
                    schema: %s
                    purpose: <plain words, users read this in their export>
                    sensitivity: <none | personal | health>
                    basis: <none | contract | explicit_consent | legal_obligation>
                    keep: <account_life, or a period such as P12M>
                    then: <plain words, for example Deleted>""".formatted(name, name, schema.name().toLowerCase()))
                .forEach(problems::add);
        listed.stream().filter(name -> !existing.contains(name))
                .map(name -> "Table %s doesn't exist. Remove it from config/retention.yaml".formatted(name))
                .forEach(problems::add);
        return problems;
    }

    private JdbcClient identity() {
        return context.getBean("identityJdbcClient", JdbcClient.class);
    }

    private static List<String> tablesOf(JdbcClient database) {
        return database.sql("SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE()")
                .query(String.class).list();
    }

    private static List<String> tablesWithUserId(JdbcClient database) {
        return database.sql("SELECT table_name FROM information_schema.columns WHERE table_schema = DATABASE() "
                + "AND column_name = 'user_id'").query(String.class).list();
    }
}
