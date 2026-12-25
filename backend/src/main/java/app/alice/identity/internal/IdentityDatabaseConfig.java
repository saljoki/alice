package app.alice.identity.internal;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationInitializer;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.JdbcTransactionManager;

/**
 * Second database, with its own user and its own migrations.
 *
 * <p>Spring Boot configures the service database from {@code spring.datasource}. {@code defaultCandidate = false}
 * keeps that in place, and means that injecting a database bean by type alone gives the service one. Asking for one of
 * these beans by name would still work anywhere, so an architecture rule forbids that outside identity.
 */
@Configuration(proxyBeanMethods = false)
class IdentityDatabaseConfig {

    @Bean(defaultCandidate = false)
    @IdentityDb
    @ConfigurationProperties("alice.identity.datasource")
    DataSourceProperties identityDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean(defaultCandidate = false)
    @IdentityDb
    @ConfigurationProperties("alice.identity.datasource.hikari")
    HikariDataSource identityDataSource(@IdentityDb DataSourceProperties properties) {
        return properties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    @Bean(defaultCandidate = false)
    @IdentityDb
    FlywayMigrationInitializer identityFlywayInitializer(@IdentityDb DataSource dataSource) {
        return new FlywayMigrationInitializer(
                Flyway.configure().dataSource(dataSource).locations("classpath:db/identity").load());
    }

    @Bean(defaultCandidate = false)
    @IdentityDb
    JdbcTransactionManager identityTransactionManager(@IdentityDb DataSource dataSource) {
        return new JdbcTransactionManager(dataSource);
    }

    @Bean(defaultCandidate = false)
    @IdentityDb
    JdbcClient identityJdbcClient(@IdentityDb DataSource dataSource) {
        return JdbcClient.create(dataSource);
    }
}
