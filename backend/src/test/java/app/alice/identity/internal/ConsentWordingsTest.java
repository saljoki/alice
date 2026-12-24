package app.alice.identity.internal;

import java.util.List;

import app.alice.common.ApiException;
import app.alice.identity.Consents.Choice;
import app.alice.identity.Consents.Type;
import app.alice.identity.internal.ConsentWordings.Wording;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConsentWordingsTest {

    private static final Choice SERVICE = new Choice(Type.SERVICE, true, "s1");
    private static final Choice HEALTH = new Choice(Type.HEALTH_DATA, true, "h1");

    private final ConsentWordings wordings = new ConsentWordings("draft", List.of(
            new Wording(Type.SERVICE, "s1", true, "", ""),
            new Wording(Type.HEALTH_DATA, "h1", true, "", ""),
            new Wording(Type.REMINDERS, "r1", false, "", "")));

    @Test
    void remindersAreOptional() {
        assertThatCode(() -> wordings.requireValidForSignup(List.of(SERVICE, HEALTH))).doesNotThrowAnyException();
        assertThatCode(() -> wordings.requireValidForSignup(
                List.of(SERVICE, HEALTH, new Choice(Type.REMINDERS, false, "r1")))).doesNotThrowAnyException();
    }

    @Test
    void serviceAndHealthDataMustBothBeGiven() {
        assertRefused("consent_required", SERVICE);
        assertRefused("consent_required", HEALTH);
        assertRefused("consent_required", SERVICE, new Choice(Type.HEALTH_DATA, false, "h1"));
    }

    @Test
    void anOldTextDoesNotCount() {
        assertRefused("invalid_wording_version", SERVICE, new Choice(Type.HEALTH_DATA, true, "h0"));
    }

    @Test
    void aTypeCanNotBeThereTwice() {
        assertRefused("invalid_consents", SERVICE, HEALTH, new Choice(Type.SERVICE, false, "s1"));
    }

    @Test
    void theFileNeedsEveryType() {
        assertThatThrownBy(() -> new ConsentWordings("draft", List.of(new Wording(Type.SERVICE, "s1", true, "", ""))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private void assertRefused(String code, Choice... choices) {
        assertThatThrownBy(() -> wordings.requireValidForSignup(List.of(choices)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo(code));
    }
}
