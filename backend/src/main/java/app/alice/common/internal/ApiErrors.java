package app.alice.common.internal;

import app.alice.common.ApiException;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Turns errors into RFC 9457 problem responses. Expected refusals carry a stable {@code code}. */
@RestControllerAdvice
class ApiErrors extends ResponseEntityExceptionHandler {

    @ExceptionHandler
    ResponseEntity<ProblemDetail> refused(ApiException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(exception.status(), exception.getMessage());
        problem.setProperty("code", exception.code());
        return ResponseEntity.status(exception.status()).body(problem);
    }

    /** An address such as {@code ?days=%zz}. Tomcat only notices when something asks for a parameter. */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> unreadable(InvalidParameterException exception) {
        return ResponseEntity.of(ProblemDetail.forStatus(exception.getErrorCode())).build();
    }
}
