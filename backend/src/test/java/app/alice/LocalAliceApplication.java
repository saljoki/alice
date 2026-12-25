package app.alice;

import org.springframework.boot.SpringApplication;

/**
 * Runs the backend locally against a throwaway MySQL: {@code ./mvnw spring-boot:test-run}. Emails aren't sent. Read them,
 * with the sign-in codes, at {@code http://localhost:8080/local/emails}. {@code /local/people} has ready-made people, and
 * {@code /local/time?forwardDays=28} moves time.
 */
class LocalAliceApplication {

    public static void main(String[] args) {
        SpringApplication.from(AliceApplication::main)
                .with(MySqlTestConfiguration.class, LocalMailConfiguration.class, LocalTools.class).run(args);
    }
}
