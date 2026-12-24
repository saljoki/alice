package app.alice;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Keeps the last emails in memory instead of sending them. Only for tests and local runs, never in production. */
@TestConfiguration(proxyBeanMethods = false)
public class LocalMailConfiguration {

    @Bean
    DynamicPropertyRegistrar mailProperties() {
        return registry -> {
            registry.add("alice.identity.secret", () -> "for-tests-and-local-runs-only-not-a-secret");
            registry.add("alice.identity.mail-from", () -> "alice@example.com");
        };
    }

    @RestController
    public static class LocalMail implements MailSender {

        private static final int KEPT = 200;

        private final ConcurrentLinkedDeque<SimpleMailMessage> messages = new ConcurrentLinkedDeque<>();

        public record Message(String to, String subject, String text) {
        }

        @Override
        public void send(SimpleMailMessage... sent) {
            for (SimpleMailMessage message : sent) {
                messages.addFirst(new SimpleMailMessage(message));
                if (messages.size() > KEPT) {
                    messages.pollLast();
                }
            }
        }

        /** Newest first. */
        @GetMapping("/local/emails")
        public List<Message> to(@RequestParam(required = false) String to) {
            return messages.stream()
                    .map(message -> new Message(message.getTo()[0], message.getSubject(), message.getText()))
                    .filter(message -> to == null || message.to().equals(to)).toList();
        }
    }
}
