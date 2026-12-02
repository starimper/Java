package spring.sis1.shared.web;

import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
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
import spring.sis1.course.domain.CourseConflictException;
import spring.sis1.enrollment.domain.EnrollmentConflictException;
import spring.sis1.shared.InvalidRequestException;
import spring.sis1.shared.NotFoundException;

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

    // The database is the last line of defence: the unique index on active enrollments, the unique
    // course code and the CHECK constraints. A request that passes the service checks but loses a
    // race (two concurrent duplicates) ends up here, as a 409 instead of a 500.
    // The SQL message is logged, never sent to the client.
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

    // Two requests changed the same enrollment at once; the loser is rolled back. Safe to retry.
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

    // A domain rule was broken (e.g. credits = 9) or an unsupported ?sort= property was asked for.
    @ExceptionHandler(InvalidRequestException.class)
    public ProblemDetail invalidRequest(InvalidRequestException ex) {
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

    // @Valid @RequestBody failed on a method with no directly-constrained parameter.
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

    // Since Spring 6.1, a method with ANY directly-constrained parameter (like
    // @PathVariable @Positive long id) reports ALL of its validation failures, including those of
    // its @Valid @RequestBody, through this exception instead of MethodArgumentNotValidException.
    // Both overrides produce the same body, so every 400 from bean validation looks alike.
    //
    // getAllValidationResults() is the Spring 6.1 name (Boot 3.3). Spring 6.2 renamed it to
    // getParameterValidationResults(); if you ever move to Boot 3.4+, switch to the new name.
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        List<FieldErrorItem> errors = new ArrayList<>();
        for (ParameterValidationResult result : ex.getAllValidationResults()) {
            if (result instanceof ParameterErrors nested) {
                // a @Valid object (e.g. the @RequestBody) with errors on its own fields
                for (FieldError fe : nested.getFieldErrors()) {
                    errors.add(new FieldErrorItem(fe.getField(), fe.getDefaultMessage()));
                }
            } else {
                // a directly-constrained parameter, e.g. @PathVariable @Positive long id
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
