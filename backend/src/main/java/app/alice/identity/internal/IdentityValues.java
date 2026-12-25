package app.alice.identity.internal;

import java.time.Duration;
import java.util.List;

/** The values in {@code config/identity.yaml}. */
record IdentityValues(String status, Code code, Signup signup, Session session, Limits limits, Emails emails) {

    record Code(int validMinutes, int tries) {

        Code {
            require(validMinutes >= 1 && validMinutes <= 60, "code.validMinutes");
            require(tries >= 1 && tries <= 10, "code.tries");
        }

        Duration valid() {
            return Duration.ofMinutes(validMinutes);
        }
    }

    record Signup(int validMinutes) {

        Signup {
            require(validMinutes >= 5, "signup.validMinutes");
        }

        Duration valid() {
            return Duration.ofMinutes(validMinutes);
        }
    }

    record Session(int idleDays, int absoluteDays, int touchMinutes, int freshMinutes) {

        Session {
            require(idleDays >= 1 && idleDays <= absoluteDays, "session.idleDays");
            require(touchMinutes >= 1 && Duration.ofMinutes(touchMinutes).compareTo(Duration.ofDays(idleDays)) < 0,
                    "session.touchMinutes");
            require(freshMinutes >= 1 && freshMinutes <= 60, "session.freshMinutes");
        }

        Duration idle() {
            return Duration.ofDays(idleDays);
        }

        Duration absolute() {
            return Duration.ofDays(absoluteDays);
        }

        Duration touch() {
            return Duration.ofMinutes(touchMinutes);
        }

        Duration fresh() {
            return Duration.ofMinutes(freshMinutes);
        }
    }

    record Limits(List<Limit> codesPerAddress, List<Limit> codesPerClient, List<Limit> triesPerClient) {

        Limits {
            require(!codesPerAddress.isEmpty() && !codesPerClient.isEmpty() && !triesPerClient.isEmpty(), "limits");
        }
    }

    record Limit(int max, int perMinutes) {

        Limit {
            require(max >= 1 && perMinutes >= 1, "limits");
        }
    }

    record Emails(Email signInCode, Email emailChangeCode, Email emailChanged, Email inactiveAccountWillBeDeleted,
            Email accountDeletionRequested, Email consentWithdrawn) {

        Emails {
            require(signInCode.text().contains("{code}") && emailChangeCode.text().contains("{code}"),
                    "emails: a code email without {code}");
        }
    }

    record Email(String subject, String text) {

        Email {
            require(!subject.isBlank() && !text.isBlank(), "emails");
        }
    }

    private static void require(boolean valid, String field) {
        if (!valid) {
            throw new IllegalArgumentException("Invalid value in config/identity.yaml: " + field);
        }
    }
}
