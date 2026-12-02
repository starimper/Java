package spring.practice4.web.error;

import spring.practice4.exception.CourseConflictException;
import spring.practice4.exception.EnrollmentConflictException;
import spring.practice4.exception.NotFoundException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.List;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail notFound(NotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(NOT_FOUND, ex.getMessage());
        pd.setTitle("Not found");
        pd.setType(URI.create("https://enrollment.kbtu.kz/errors/not-found"));
        return pd;
    }

    @ExceptionHandler(EnrollmentConflictException.class)
    public ProblemDetail conflict(EnrollmentConflictException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(CONFLICT, ex.getMessage());
        pd.setTitle("Enrollment conflict");
        pd.setType(URI.create("https://enrollment.kbtu.kz/errors/conflict"));
        pd.setProperty("reason", ex.reason());
        if (ex.conflictingEnrollmentId() != null) {
            pd.setProperty("conflictingEnrollmentId", ex.conflictingEnrollmentId());
        }
        return pd;
    }

    @ExceptionHandler(CourseConflictException.class)
    public ProblemDetail courseConflict(CourseConflictException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(CONFLICT, ex.getMessage());
        pd.setTitle("Course conflict");
        pd.setType(URI.create("https://enrollment.kbtu.kz/errors/conflict"));
        pd.setProperty("reason", "DUPLICATE_CODE");
        return pd;
    }


    @ExceptionHandler(PropertyReferenceException.class)
    public ProblemDetail badSortProperty(PropertyReferenceException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        pd.setTitle("Invalid request");
        pd.setType(URI.create("https://enrollment.kbtu.kz/errors/validation"));
        return pd;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail fallback(Exception ex) {
        logger.error("Unhandled exception", ex);
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
        pd.setTitle("Internal server error");
        pd.setType(URI.create("https://enrollment.kbtu.kz/errors/internal"));
        return pd;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                    HttpHeaders headers,
                                                                    HttpStatusCode status,
                                                                    WebRequest request) {
        List<FieldErrorItem> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new FieldErrorItem(fe.getField(), fe.getDefaultMessage()))
                .toList();

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, errors.size() + " field(s) are invalid");
        pd.setTitle("Invalid request");
        pd.setType(URI.create("https://enrollment.kbtu.kz/errors/validation"));
        pd.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(pd);
    }

    public record FieldErrorItem(String field, String message) {
    }
}
