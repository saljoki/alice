package app.alice.common.internal;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.boot.diagnostics.FailureAnalyzer;

/**
 * Says why the application didn't start: a setting that is missing or wrong, or a release that isn't approved. The logs
 * in production leave out the messages of errors ({@link MessageFreeStackTracePrinter}), but at that point no user can
 * have entered anything yet.
 */
class StartupFailure implements FailureAnalyzer {

    @Override
    public @Nullable FailureAnalysis analyze(Throwable failure) {
        Throwable cause = failure;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause instanceof IllegalStateException || cause instanceof IllegalArgumentException
                ? new FailureAnalysis(cause.getMessage(), null, failure) : null;
    }
}
