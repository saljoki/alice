package app.alice.assessment.internal;

import java.util.List;

import app.alice.common.ApiException;
import org.springframework.http.HttpStatus;

/** Tells the client which items still need an answer. */
class UnansweredException extends ApiException {

    private final List<String> missing;

    UnansweredException(List<String> missing) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "unanswered", "Every item needs an answer");
        this.missing = missing;
    }

    List<String> missing() {
        return missing;
    }
}
