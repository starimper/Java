package spring.sis1.enrollment.infra.outbox;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/** Plain SQL for the outbox table. Every method takes part in the caller's transaction. */
@Repository
public class OutboxRepository {

    private final JdbcTemplate jdbc;

    public OutboxRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void add(UUID eventId, String topic, String key, String payloadJson) {
        jdbc.update("INSERT INTO outbox_event (event_id, topic, msg_key, payload) VALUES (?, ?, ?, ?::jsonb)",
                eventId, topic, key, payloadJson);
    }

    /**
     * The oldest unpublished rows, locked until the end of the transaction. SKIP LOCKED: if another relay is working
     * on a row, this one skips it instead of waiting.
     */
    public List<OutboxMessage> lockUnpublished(int limit) {
        return jdbc.query("""
                        SELECT id, topic, msg_key, payload::text AS payload
                        FROM outbox_event
                        WHERE published_at IS NULL
                        ORDER BY id
                        LIMIT ?
                        FOR UPDATE SKIP LOCKED
                        """,
                (rs, rowNum) -> new OutboxMessage(rs.getLong("id"), rs.getString("topic"),
                        rs.getString("msg_key"), rs.getString("payload")),
                limit);
    }

    public void markPublished(long id) {
        jdbc.update("UPDATE outbox_event SET published_at = now() WHERE id = ?", id);
    }
}
