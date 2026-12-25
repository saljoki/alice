package app.alice.identity.internal;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import app.alice.common.ApiException;
import app.alice.config.ConfigFiles;
import app.alice.identity.UserNotices.Notice;
import app.alice.identity.internal.Identities.Identity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class EmailsTest {

    private final ApplicationContextRunner production = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class))
            .withBean(Identities.class, () -> mock(Identities.class))
            .withBean(ConfigFiles.class)
            .withUserConfiguration(IdentityConfig.class, KeyedHash.class, Emails.class)
            .withPropertyValues("alice.identity.mail-from=alice@example.com", "alice.identity.secret=" + "x".repeat(32));

    @Test
    void productionStartsOnlyWithAMailServerASenderAndASecret() {
        ApplicationContextRunner withMailServer = production.withPropertyValues("spring.mail.host=smtp.example.com");
        withMailServer.run(context -> assertThat(context).hasNotFailed());
        production.run(context -> assertThat(context).hasFailed());
        withMailServer.withPropertyValues("alice.identity.secret=" + "x".repeat(31))
                .run(context -> assertThat(context).hasFailed());
        new ApplicationContextRunner().withUserConfiguration(KeyedHash.class)
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void aFailedDeliveryIsReportedWithoutTheAddress(CapturedOutput output) {
        UUID userId = UUID.randomUUID();
        EmailAddress address = EmailAddress.of("sam@example.com");
        Identities identities = mock(Identities.class);
        when(identities.find(userId)).thenReturn(Optional.of(new Identity(userId, address, Instant.EPOCH, Instant.EPOCH)));
        MailSender sender = mock(MailSender.class);
        doThrow(new MailSendException("550 <sam@example.com> unknown")).when(sender).send(any(SimpleMailMessage.class));
        production.withPropertyValues("spring.mail.host=smtp.example.com").run(context -> {
            Emails emails = new Emails(sender, identities, context.getBean(IdentityValues.class), "alice@example.com");

            assertThatThrownBy(() -> emails.send(userId, Notice.ACCOUNT_DELETION_REQUESTED))
                    .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo("email_not_sent"))
                    .hasNoCause();
        });
        assertThat(output).contains("MailSendException").doesNotContain("sam@");
    }
}
