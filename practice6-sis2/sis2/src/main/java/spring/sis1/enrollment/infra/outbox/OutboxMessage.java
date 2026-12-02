package spring.sis1.enrollment.infra.outbox;

/** One row of outbox_event that still has to be sent to Kafka. */
public record OutboxMessage(long id, String topic, String key, String payload) {
}
