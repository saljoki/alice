package app.alice.privacy.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import app.alice.BackendTest;
import app.alice.common.PersonalData;
import app.alice.common.Uuids;
import app.alice.privacy.internal.Retention.Schema;
import app.alice.privacy.internal.Retention.Table;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Gives two people a row in every table there is, and deletes one of them with the real modules. Covers new tables by itself. */
@BackendTest
class EveryTableDeletionTest {

    @Autowired
    ApplicationContext context;

    @Autowired
    JdbcClient service;

    @Autowired
    PlatformTransactionManager serviceTransactions;

    @Autowired
    Retention retention;

    @Autowired
    List<PersonalData> modules;

    @Autowired
    Clock clock;

    @TempDir
    Path outsideTheDatabase;

    private final UUID deleted = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    @AfterEach
    void removeTheRows() {
        for (UUID user : List.of(deleted, other)) {
            for (Schema schema : Schema.values()) {
                withoutForeignKeys(schema, database -> tables(schema).forEach(table ->
                        database.sql("DELETE FROM " + table.name() + " WHERE user_id = ?").param(Uuids.toBytes(user)).update()));
            }
        }
    }

    @Test
    void removesEveryRowOfTheUserExceptProofAndNobodyElses() {
        for (Schema schema : Schema.values()) {
            withoutForeignKeys(schema, database -> tables(schema).forEach(table -> {
                insertRow(database, table.name(), deleted);
                insertRow(database, table.name(), other);
            }));
        }
        AccountEraser eraser = new AccountEraser(modules, new DeletionStore(service),
                new DeletionLog(outsideTheDatabase.toString()), retention, service, clock);

        assertThat(eraser.eraseAll(List.of(deleted))).isZero();

        assertThat(tables(Schema.SERVICE)).isNotEmpty();
        for (Schema schema : Schema.values()) {
            assertThat(tables(schema)).allSatisfy(table -> {
                assertThat(rows(schema, table, deleted)).as(table.name()).isEqualTo(table.outlivesAccount() ? 1 : 0);
                assertThat(rows(schema, table, other)).as(table.name() + " of someone else").isEqualTo(1);
            });
        }
    }

    /** The tables with a user ID that a module on this branch looks after. */
    private List<Table> tables(Schema schema) {
        List<String> covered = modules.stream().flatMap(module -> module.tables().stream()).toList();
        List<String> withUser = database(schema).sql("SELECT table_name FROM information_schema.columns "
                + "WHERE table_schema = DATABASE() AND column_name = 'user_id'").query(String.class).list();
        return retention.tables(schema).stream()
                .filter(table -> covered.contains(table.name()) && withUser.contains(table.name())).toList();
    }

    private int rows(Schema schema, Table table, UUID user) {
        return database(schema).sql("SELECT COUNT(*) FROM " + table.name() + " WHERE user_id = ?")
                .param(Uuids.toBytes(user)).query(Integer.class).single();
    }

    /** Every ID in the row is the user's own, so that references between the tables fit. */
    private static void insertRow(JdbcClient database, String table, UUID user) {
        Map<String, Object> values = new TreeMap<>();
        database.sql("""
                        SELECT column_name AS name, data_type AS type, character_maximum_length AS length
                        FROM information_schema.columns
                        WHERE table_schema = DATABASE() AND table_name = ? AND extra NOT LIKE '%GENERATED%'
                          AND extra NOT LIKE '%auto_increment%'""")
                .param(table).query(row -> {
                    int length = row.getInt("length");
                    values.put(row.getString("name"), switch (row.getString("type")) {
                        case "binary" -> Arrays.copyOf(Uuids.toBytes(user), length);
                        case "json" -> "{}";
                        case "date" -> "2026-01-05";
                        case "datetime" -> "2026-01-05 09:00:00";
                        case "char", "varchar" -> user.toString().substring(0, Math.min(length, 36));
                        default -> 1;
                    });
                });
        database.sql("INSERT INTO " + table + " (" + String.join(", ", values.keySet()) + ") VALUES ("
                        + values.keySet().stream().map(name -> "?").collect(Collectors.joining(", ")) + ")")
                .params(List.copyOf(values.values())).update();
    }

    /** Only while the test itself writes, so that it needn't know in which order the tables refer to each other. */
    private void withoutForeignKeys(Schema schema, Consumer<JdbcClient> work) {
        PlatformTransactionManager transactions = schema == Schema.SERVICE ? serviceTransactions
                : context.getBean("identityTransactionManager", PlatformTransactionManager.class);
        JdbcClient database = database(schema);
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            database.sql("SET FOREIGN_KEY_CHECKS = 0").update();
            work.accept(database);
            database.sql("SET FOREIGN_KEY_CHECKS = 1").update();
        });
    }

    private JdbcClient database(Schema schema) {
        return schema == Schema.SERVICE ? service : context.getBean("identityJdbcClient", JdbcClient.class);
    }
}
