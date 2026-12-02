package spring.sis1.enrollment.domain;

/** A business-rule conflict. reason is a stable machine-readable code such as COURSE_FULL. */
public class EnrollmentConflictException extends RuntimeException {

    private final String reason;
    private final Long conflictingEnrollmentId;

    public EnrollmentConflictException(String message, String reason, Long conflictingEnrollmentId) {
        super(message);
        this.reason = reason;
        this.conflictingEnrollmentId = conflictingEnrollmentId;
    }

    public String reason() { return reason; }
    public Long conflictingEnrollmentId() { return conflictingEnrollmentId; }
}
