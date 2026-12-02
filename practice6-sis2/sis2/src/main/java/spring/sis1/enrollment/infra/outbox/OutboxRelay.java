package spring.sis1.enrollment.infra.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import spring.sis1.enrollment.domain.StudentEnrolled;
import spring.sis1.enrollment.infra.kafka.EnrollmentEventsProducer;

import java.util.List;

/**
 * Sends the rows of the outbox to Kafka, oldest first, and marks each one as published.
 *
 * <p>Delivery is AT LEAST ONCE: if the app dies after Kafka accepted a message but before the row is marked, the next
 * run sends it again. That is fine, the consumer ignores a repeated eventId (processed_event).
 *
 * <p>The first failure stops the batch: the next rows are not sent before it, so events stay in order. The failed row
 * and everything after it stay unpublished and are tried again on the next run (Kafka down = the rows just wait).
 * Run ONE instance of the application: with several, SKIP LOCKED keeps them from sending the same row at the same
 * time but cannot keep the global order.
 */
@Component
@ConditionalOnProperty(name = "outbox.relay.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxRepository outbox;
    private final EnrollmentEventsProducer producer;
    private final ObjectMapper mapper;
    private final int batchSize;

    public OutboxRelay(OutboxRepository outbox, EnrollmentEventsProducer producer, ObjectMapper mapper,
                       @Value("${outbox.relay.batch-size:50}") int batchSize) {
        this.outbox = outbox;
        this.producer = producer;
        this.mapper = mapper;
        this.batchSize = batchSize;
    }

    /** @return how many events were sent in this run */
    @Scheduled(fixedDelayString = "${outbox.relay.poll-interval-ms:1000}")
    @Transactional
    public int relayBatch() {
        List<OutboxMessage> batch = outbox.lockUnpublished(batchSize);
        int sent = 0;
        for (OutboxMessage message : batch) {
            try {
                producer.publish(mapper.readValue(message.payload(), StudentEnrolled.class));
            } catch (JsonProcessingException | RuntimeException ex) {
                log.warn("Outbox row {} not sent, {} row(s) wait for the next run: {}",
                        message.id(), batch.size() - sent, ex.toString());
                break;
            }
            outbox.markPublished(message.id());
            sent++;
        }
        return sent;
    }
}
