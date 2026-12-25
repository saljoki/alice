package app.alice.common;

import java.sql.SQLException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Describes an error without its message, because messages quote what people entered: MySQL repeats the duplicate
 * email address, Jackson the rejected answer. Use this instead of passing an exception to the logger.
 */
public final class ErrorSummary {

    private ErrorSummary() {
    }

    /** The type of the error and of each cause, with where they came from. */
    public static String of(Throwable error) {
        StringBuilder text = new StringBuilder();
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable cause = error; cause != null && seen.add(cause); cause = cause.getCause()) {
            text.append(text.isEmpty() ? "" : "Caused by: ").append(cause.getClass().getName());
            if (cause instanceof SQLException sql) {
                text.append(" (state ").append(sql.getSQLState()).append(", code ").append(sql.getErrorCode()).append(')');
            }
            for (StackTraceElement frame : cause.getStackTrace()) {
                text.append("\n\tat ").append(frame);
            }
            text.append('\n');
        }
        return text.toString();
    }
}
