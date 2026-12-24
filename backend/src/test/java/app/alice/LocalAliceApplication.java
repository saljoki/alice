package app.alice;

import org.springframework.boot.SpringApplication;

/** Runs the backend locally against a throwaway MySQL: {@code ./mvnw spring-boot:test-run}. */
class LocalAliceApplication {

    public static void main(String[] args) {
        SpringApplication.from(AliceApplication::main).with(MySqlTestConfiguration.class).run(args);
    }
}
