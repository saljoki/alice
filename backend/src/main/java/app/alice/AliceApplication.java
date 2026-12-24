package app.alice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/** Without the exclusion, Spring Boot creates a default user and logs its password. */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class AliceApplication {

    public static void main(String[] args) {
        var context = SpringApplication.run(AliceApplication.class, args);
        if (context.getEnvironment().containsProperty("alice.job")) {
            System.exit(SpringApplication.exit(context));
        }
    }
}
