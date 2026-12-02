package spring.sis3.enrollment.infra.outbox;

public record OutboxMessage(long id, String topic, String key, String payload) {
}
