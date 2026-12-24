package app.alice.identity.internal;

import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import app.alice.BackendTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

@BackendTest
class IdentityDatabaseTest {

    @Autowired
    ApplicationContext context;

    @Autowired
    JdbcClient service;

    @Autowired
    @IdentityDb
    JdbcClient identity;

    @Autowired
    @IdentityDb
    JdbcTransactionManager identityTransactions;

    @Test
    void eachDatabaseRunsItsOwnMigrations() {
        assertThat(tablesSeenBy(identity)).contains("account_identity", "flyway_schema_history").doesNotContain("account");
        assertThat(tablesSeenBy(service)).contains("account", "flyway_schema_history").doesNotContain("account_identity");
    }

    @Test
    void neitherUserCanReadTheOtherSchema() {
        assertDenied(service, "SELECT email FROM identity.account_identity");
        assertDenied(identity, "SELECT user_id FROM service.account");
    }

    @Test
    void withoutAQualifierEverythingUsesTheServiceDatabase() {
        assertThat(service.sql("SELECT DATABASE()").query(String.class).single()).isEqualTo("service");
        assertThat(context.getBean(PlatformTransactionManager.class)).isNotSameAs(identityTransactions);
        assertThat(identityTransactions.getDataSource()).isSameAs(context.getBean("identityDataSource"));
    }

    @Test
    void bothSessionsRunInUtc() {
        assertThat(sessionTimeZone(service)).isEqualTo("+00:00");
        assertThat(sessionTimeZone(identity)).isEqualTo("+00:00");
    }

    @Test
    @Transactional("identityTransactionManager")
    void emailsMatchExactlyAndMustBeLowerCase() {
        insertEmail("rene@example.com");
        insertEmail("ren\u00e9@example.com");

        assertThatExceptionOfType(DuplicateKeyException.class).isThrownBy(() -> insertEmail("rene@example.com"));
        assertThatExceptionOfType(DataAccessException.class).isThrownBy(() -> insertEmail("Other@example.com"))
                .withMessageContaining("ck_account_identity_email_lower");
    }

    private void insertEmail(String email) {
        UUID userId = UUID.randomUUID();
        byte[] id = ByteBuffer.allocate(16).putLong(userId.getMostSignificantBits())
                .putLong(userId.getLeastSignificantBits()).array();
        identity.sql("INSERT INTO account_identity (user_id, email, created_at, last_active_at) VALUES (?, ?, ?, ?)")
                .params(id, email, LocalDateTime.of(2026, 1, 1, 0, 0), LocalDateTime.of(2026, 1, 1, 0, 0)).update();
    }

    private static List<String> tablesSeenBy(JdbcClient client) {
        return client.sql("SELECT table_name FROM information_schema.tables WHERE table_schema IN ('identity', 'service')")
                .query(String.class).list();
    }

    private static String sessionTimeZone(JdbcClient client) {
        return client.sql("SELECT @@session.time_zone").query(String.class).single();
    }

    private static void assertDenied(JdbcClient client, String sql) {
        assertThatExceptionOfType(DataAccessException.class).isThrownBy(() -> client.sql(sql).query().listOfRows())
                .havingRootCause().withMessageContaining("command denied");
    }
}
