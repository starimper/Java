package spring.sis3.enrollment.infra.kafka;

/** Kafka did not confirm a message (broker down, timeout, interrupted). The outbox relay keeps the row and retries. */
public class EventPublishException extends RuntimeException {

    public EventPublishException(String message, Throwable cause) {
        super(message, cause);
    }
}
