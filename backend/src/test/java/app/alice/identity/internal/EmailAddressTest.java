package app.alice.identity.internal;

import app.alice.common.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailAddressTest {

    @ParameterizedTest
    @ValueSource(strings = {"sam@example.com", "  Sam@Example.COM \n", "SAM@EXAMPLE.COM"})
    void spellingsOfOneAddressAreTheSame(String typed) {
        assertThat(EmailAddress.of(typed)).isEqualTo(new EmailAddress("sam@example.com"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a@b.co", "first.last+alice@mail.example.co.uk", "o'neil@example.ie", "x@1.com"})
    void acceptsOrdinaryAddresses(String typed) {
        assertThat(EmailAddress.of(typed).value()).isEqualTo(typed);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "sam", "sam@", "@example.com", "sam@example", "sam@@example.com", "sam@example..com",
            "sam@-example.com", "a b@example.com", "a@example.com,b@example.com", "Sam <sam@example.com>",
            "sam@example.com\nBcc: other@example.com", ".sam@example.com", "sam.@example.com", "s..am@example.com",
            "s\u0430m@example.com", "sam@ex\u00e4mple.com"})
    void refusesAnythingElse(String typed) {
        assertThatThrownBy(() -> EmailAddress.of(typed)).isInstanceOf(ApiException.class);
    }

    @Test
    void refusesAnAddressThatIsTooLong() {
        String domain = "a.".repeat(94) + "com";

        assertThat(EmailAddress.of("x".repeat(62) + "@" + domain).value()).hasSize(254);
        assertThatThrownBy(() -> EmailAddress.of("x".repeat(63) + "@" + domain)).isInstanceOf(ApiException.class);
    }

    @ParameterizedTest
    @CsvSource({"sam@example.com, sam@example.com", "sam+alice@example.com, sam@example.com", "sam+a+b@example.com, sam@example.com",
            "+sam@example.com, +sam@example.com"})
    void aTagStillLeadsToTheSameMailbox(String address, String mailbox) {
        assertThat(EmailAddress.of(address).mailbox()).isEqualTo(mailbox);
    }

    @Test
    void staysOutOfLogs() {
        assertThat(EmailAddress.of("sam@example.com")).asString().doesNotContain("sam");
    }
}
