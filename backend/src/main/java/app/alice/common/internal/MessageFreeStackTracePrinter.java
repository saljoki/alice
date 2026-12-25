package app.alice.common.internal;

import java.io.IOException;

import app.alice.common.ErrorSummary;
import org.springframework.boot.logging.StackTracePrinter;

/** Used by the JSON logs in production, for the errors that libraries log themselves. See {@link ErrorSummary}. */
class MessageFreeStackTracePrinter implements StackTracePrinter {

    @Override
    public void printStackTrace(Throwable error, Appendable out) throws IOException {
        out.append(ErrorSummary.of(error));
    }
}
