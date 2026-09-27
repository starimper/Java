package spring.sis1.exception;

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