package spring.sis3.notification.infra.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import spring.sis3.enrollment.domain.StudentEnrolled;
import spring.sis3.enrollment.infra.kafka.EnrollmentTopics;
import spring.sis3.notification.app.NotificationService;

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
