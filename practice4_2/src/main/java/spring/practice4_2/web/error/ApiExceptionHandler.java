package spring.practice4_2.web.error;

import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import spring.practice4_2.exception.CourseConflictException;
import spring.practice4_2.exception.EnrollmentConflictException;
import spring.practice4_2.exception.NotFoundException;

import java.net.URI;
import java.util.ArrayList;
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

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail dataIntegrity(DataIntegrityViolationException ex) {
        logger.warn("Data integrity violation: " + ex.getMostSpecificCause().getMessage());
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                CONFLICT, "The request conflicts with data that already exists");
        pd.setTitle("Data conflict");
        pd.setType(URI.create("https://enrollment.kbtu.kz/errors/conflict"));
        pd.setProperty("reason", "DATA_INTEGRITY");
        return pd;
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail concurrentUpdate(OptimisticLockingFailureException ex) {
        logger.warn("Optimistic lock failure: " + ex.getMessage());
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                CONFLICT, "The resource was modified by another request, please retry");
        pd.setTitle("Concurrent update");
        pd.setType(URI.create("https://enrollment.kbtu.kz/errors/conflict"));
        pd.setProperty("reason", "CONCURRENT_UPDATE");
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
        return validationProblem(errors);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        List<FieldErrorItem> errors = new ArrayList<>();
        for (ParameterValidationResult result : ex.getAllValidationResults()) {
            if (result instanceof ParameterErrors nested) {
                for (FieldError fe : nested.getFieldErrors()) {
                    errors.add(new FieldErrorItem(fe.getField(), fe.getDefaultMessage()));
                }
            } else {
                String name = result.getMethodParameter().getParameterName();
                for (MessageSourceResolvable error : result.getResolvableErrors()) {
                    errors.add(new FieldErrorItem(name, error.getDefaultMessage()));
                }
            }
        }
        return validationProblem(errors);
    }

    private ResponseEntity<Object> validationProblem(List<FieldErrorItem> errors) {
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
