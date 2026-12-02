package spring.sis3.enrollment.infra.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import spring.sis3.enrollment.domain.StudentEnrolled;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Sends StudentEnrolled to Kafka and WAITS for the broker's confirmation. Key = enrollment id (the aggregate id), so
 * one enrollment's events stay ordered. It runs on the outbox relay thread, never on an HTTP thread, so waiting is fine
 * and is exactly what the relay needs: it marks a row as published only after this method returned.
 */
@Component
public class EnrollmentEventsProducer {

    private static final Logger log = LoggerFactory.getLogger(EnrollmentEventsProducer.class);
    private static final long CONFIRMATION_TIMEOUT_SECONDS = 10;

    private final KafkaTemplate<String, StudentEnrolled> kafka;

    public EnrollmentEventsProducer(KafkaTemplate<String, StudentEnrolled> kafka) {
        this.kafka = kafka;
    }

    /** @throws EventPublishException if Kafka did not confirm the message in time (the caller decides what to do) */
    public void publish(StudentEnrolled event) {
        String key = String.valueOf(event.enrollmentId());
        try {
            SendResult<String, StudentEnrolled> result = kafka.send(EnrollmentTopics.ENROLLED, key, event)
                    .get(CONFIRMATION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            log.info("Published StudentEnrolled {} key={} -> partition {} offset {}", event.eventId(), key,
                    result.getRecordMetadata().partition(), result.getRecordMetadata().offset());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new EventPublishException("Interrupted while publishing " + event.eventId(), ex);
        } catch (ExecutionException | TimeoutException ex) {
            throw new EventPublishException("Kafka did not confirm " + event.eventId() + ": " + ex.getMessage(), ex);
        }
    }
}
