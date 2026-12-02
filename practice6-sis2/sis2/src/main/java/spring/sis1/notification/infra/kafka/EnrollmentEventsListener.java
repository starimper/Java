package spring.sis1.notification.infra.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import spring.sis1.enrollment.domain.StudentEnrolled;
import spring.sis1.enrollment.infra.kafka.EnrollmentTopics;
import spring.sis1.notification.app.NotificationService;

/**
 * Kafka entry point of the notification feature. It is deliberately thin: the idempotency and the transaction
 * live in NotificationService, so they work (and are tested) without Kafka.
 *
 * <p>The group id is NOT the producer's: this group has its own offsets and receives every event, so another
 * feature (kitchen, analytics, ...) could read the same topic in its own group without disturbing this one.
 * concurrency = 3 matches the 3 partitions: one thread per partition, more would sit idle.
 *
 * <p>If this method throws, the record is not committed and the DefaultErrorHandler (NotificationKafkaConfig)
 * retries it, then parks it in the dead-letter topic.
 */
@Component
public class EnrollmentEventsListener {

    private static final Logger log = LoggerFactory.getLogger(EnrollmentEventsListener.class);

    public static final String GROUP_ID = "enrollment-notification";

    private final NotificationService notifications;

    public EnrollmentEventsListener(NotificationService notifications) {
        this.notifications = notifications;
    }

    @KafkaListener(topics = EnrollmentTopics.ENROLLED, groupId = GROUP_ID, concurrency = "3")
    public void on(StudentEnrolled event, @Header(KafkaHeaders.RECEIVED_PARTITION) int partition) {
        log.info("Received StudentEnrolled {} for enrollment {} from partition {}",
                event == null ? null : event.eventId(), event == null ? null : event.enrollmentId(), partition);
        notifications.handle(event);
    }
}
