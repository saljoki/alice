package app.alice.identity.internal;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The mail settings in {@code application.yaml}. Everything else in the tests keeps emails in memory. */
class MailServerTest {

    private final ApplicationContextRunner application = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class));

    @Test
    void anUnencryptedConnectionNeverSeesAnAddressOrACode() throws IOException {
        List<String> received = new CopyOnWriteArrayList<>();
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread.ofVirtual().start(() -> answerWithoutEncryption(server, received));
            application.withPropertyValues("spring.mail.host=localhost", "spring.mail.port=" + server.getLocalPort()).run(context -> {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setTo("someone@example.com");
                message.setText("123456");
                assertThatThrownBy(() -> context.getBean(JavaMailSenderImpl.class).send(message)).hasMessageContaining("STARTTLS");
            });
        }
        assertThat(received).isNotEmpty().allMatch(line -> line.startsWith("EHLO") || line.equals("QUIT"));
    }

    @Test
    void aMailServerThatDoesNotAnswerIsGivenUpOn() {
        application.withPropertyValues("spring.mail.host=localhost").run(context ->
                assertThat(context.getBean(JavaMailSenderImpl.class).getJavaMailProperties())
                        .containsEntry("mail.smtp.connectiontimeout", "5000")
                        .containsEntry("mail.smtp.timeout", "5000")
                        .containsEntry("mail.smtp.writetimeout", "5000"));
    }

    private static void answerWithoutEncryption(ServerSocket server, List<String> received) {
        try (Socket client = server.accept();
                var lines = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.US_ASCII))) {
            client.getOutputStream().write("220 mail\r\n".getBytes(StandardCharsets.US_ASCII));
            for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                received.add(line);
                client.getOutputStream().write("250 mail\r\n".getBytes(StandardCharsets.US_ASCII));
            }
        } catch (IOException closed) {
            // The test has seen enough.
        }
    }
}
