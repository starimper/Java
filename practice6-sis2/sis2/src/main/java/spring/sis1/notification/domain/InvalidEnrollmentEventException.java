package spring.sis1.notification.domain;

/**
 * The event can never be processed (a required field is missing or nonsensical). Retrying cannot help, so the
 * Kafka error handler is told not to retry it: it goes straight to the dead-letter topic.
 */
public class InvalidEnrollmentEventException extends RuntimeException {

    public InvalidEnrollmentEventException(String message) {
        super(message);
    }
}
