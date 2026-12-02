package spring.sis3.enrollment.infra.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import spring.sis3.enrollment.domain.StudentEnrolled;
import spring.sis3.enrollment.infra.kafka.EnrollmentEventsProducer;

import java.util.List;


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
