package app.alice.identity.internal;

import java.util.UUID;

import app.alice.common.ApiException;
import app.alice.identity.UserNotices;
import app.alice.identity.internal.IdentityValues.Email;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Service;

/**
 * Sends the emails in {@code config/identity.yaml}. Spring Boot only offers a {@link MailSender} when an SMTP host is
 * set, so without one the application doesn't start.
 */
@Service
class Emails implements UserNotices {

    private static final Logger log = LoggerFactory.getLogger(Emails.class);

    private final MailSender sender;
    private final Identities identities;
    private final IdentityValues values;
    private final String from;

    Emails(MailSender sender, Identities identities, IdentityValues values,
            @Value("${alice.identity.mail-from}") String from) {
        this.sender = sender;
        this.identities = identities;
        this.values = values;
        this.from = from;
    }

    void sendSignInCode(EmailAddress to, String code) {
        send(to, withCode(values.emails().signInCode(), code));
    }

    void sendEmailChangeCode(EmailAddress to, String code) {
        send(to, withCode(values.emails().emailChangeCode(), code));
    }

    void sendEmailChanged(EmailAddress formerAddress) {
        send(formerAddress, values.emails().emailChanged());
    }

    @Override
    public void send(UUID userId, Notice notice) {
        EmailAddress to = identities.find(userId).orElseThrow(() -> ApiException.notFound("User")).email();
        send(to, switch (notice) {
            case INACTIVE_ACCOUNT_WILL_BE_DELETED -> values.emails().inactiveAccountWillBeDeleted();
            case ACCOUNT_DELETION_REQUESTED -> values.emails().accountDeletionRequested();
            case CONSENT_WITHDRAWN -> values.emails().consentWithdrawn();
        });
    }

    private Email withCode(Email email, String code) {
        return new Email(email.subject(), email.text()
                .replace("{code}", code)
                .replace("{minutes}", String.valueOf(values.code().validMinutes())));
    }

    private void send(EmailAddress to, Email email) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to.value());
        message.setSubject(email.subject());
        message.setText(email.text());
        try {
            sender.send(message);
        } catch (MailException e) {
            // Mail servers repeat the address in their answers, so neither the message nor the cause may be logged.
            log.error("Couldn't send an email: {}", e.getClass().getSimpleName());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "email_not_sent", "The email could not be sent");
        }
    }
}
