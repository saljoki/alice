package app.alice.identity.internal;

import java.util.Locale;
import java.util.regex.Pattern;

import app.alice.common.ApiException;
import org.springframework.http.HttpStatus;

/**
 * An address in the one form that is stored and compared: trimmed and lower case.
 *
 * <p>Only ASCII is accepted, as in the {@code <input type="email">} of a browser. That rules out look-alike letters,
 * and different spellings of one letter that would become two accounts. A dot at an end or next to another dot is
 * also out, because no email can be sent there.
 */
record EmailAddress(String value) {

    private static final int MAX_LENGTH = 254;
    private static final String ATOM = "[a-z0-9!#$%&'*+/=?^_`{|}~-]+";
    private static final Pattern FORMAT = Pattern.compile(
            "(?=[^@]{1,64}@)" + ATOM + "(?:\\." + ATOM + ")*@[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?"
                    + "(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+");

    static EmailAddress of(String typed) {
        String address = typed.strip().toLowerCase(Locale.ROOT);
        if (address.length() > MAX_LENGTH || !FORMAT.matcher(address).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_email", "Not an email address");
        }
        return new EmailAddress(address);
    }

    /** Most providers deliver {@code sam+anything@} to {@code sam@}, so a limit for one person has to ignore the rest. */
    String mailbox() {
        return value.replaceFirst("(?<=.)\\+[^@]*@", "@");
    }

    /** Keeps the address out of logs and error messages. */
    @Override
    public String toString() {
        return "EmailAddress[hidden]";
    }
}
