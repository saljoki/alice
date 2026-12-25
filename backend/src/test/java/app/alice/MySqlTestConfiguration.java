package app.alice;

import java.util.Map;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.MountableFile;

/** A real MySQL with the same schemas, users and grants as production. */
@TestConfiguration(proxyBeanMethods = false)
public class MySqlTestConfiguration {

    @Bean
    MySQLContainer mysql() {
        return new MySQLContainer("mysql:8.4")
                .withTmpFs(Map.of("/var/lib/mysql", "rw"))
                .withCommand("--performance-schema=OFF", "--innodb-buffer-pool-size=64M", "--disable-log-bin")
                .withCopyFileToContainer(
                        MountableFile.forClasspathResource("mysql/schemas-and-users.sql"),
                        "/docker-entrypoint-initdb.d/schemas-and-users.sql");
    }

    @Bean
    DynamicPropertyRegistrar databaseProperties(MySQLContainer mysql) {
        return registry -> {
            registry.add("spring.datasource.url", () -> url(mysql, "service"));
            registry.add("spring.datasource.username", () -> "service_app");
            registry.add("spring.datasource.password", () -> "test-only");
            registry.add("alice.identity.datasource.url", () -> url(mysql, "identity"));
            registry.add("alice.identity.datasource.username", () -> "identity_app");
            registry.add("alice.identity.datasource.password", () -> "test-only");
            registry.add("alice.release.allow-draft", () -> true);
            registry.add("alice.analytics.strict", () -> true);
        };
    }

    private static String url(MySQLContainer mysql, String schema) {
        return "jdbc:mysql://%s:%d/%s".formatted(mysql.getHost(), mysql.getMappedPort(3306), schema);
    }
}
