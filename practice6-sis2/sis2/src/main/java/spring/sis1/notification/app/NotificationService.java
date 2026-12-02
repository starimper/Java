package spring.sis1.notification.app;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import spring.sis1.enrollment.domain.StudentEnrolled;
import spring.sis1.notification.domain.InvalidEnrollmentEventException;
import spring.sis1.notification.domain.Notification;
import spring.sis1.notification.domain.NotificationRepository;
import spring.sis1.notification.domain.ProcessedEvents;

import java.time.Clock;
import java.util.List;

/**
 * Use cases of the notification feature. {@link #handle} is the heart of the idempotent consumer.
 *
 * <p>Kafka delivers at least once: after a crash, a rebalance or a retry the same event can arrive again. So the
 * consumer remembers every event id it has handled ({@link ProcessedEvents}) and skips repeats. The remembered id
 * and the notification are written in ONE transaction: if saving the notification fails, the id is rolled back
 * too, and the retry (or a later replay from the dead-letter topic) can handle the event properly.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final ProcessedEvents processed;
    private final NotificationRepository notifications;
    private final Clock clock;

    public NotificationService(ProcessedEvents processed, NotificationRepository notifications, Clock clock) {
        this.processed = processed;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** @return true if the event was handled now, false if it was a duplicate */
    @Transactional
    public boolean handle(StudentEnrolled event) {
        validate(event);
        if (!processed.markIfNew(event.eventId())) {
            log.info("Duplicate event {} ignored", event.eventId());
            return false;
        }
        notifications.save(Notification.enrolled(
                event.studentId(), event.courseId(), event.enrollmentId(), clock.instant()));
        return true;
    }

    @Transactional(readOnly = true)
    public List<Notification> listForStudent(long studentId) {
        return notifications.findByStudent(studentId);
    }

    // A message that can never be handled must not be retried: it is a "poison message" and goes to the DLT.
    private static void validate(StudentEnrolled event) {
        if (event == null || event.eventId() == null) {
            throw new InvalidEnrollmentEventException("event or eventId is missing");
        }
        if (event.enrollmentId() <= 0 || event.studentId() <= 0 || event.courseId() <= 0) {
            throw new InvalidEnrollmentEventException(
                    "enrollmentId, studentId and courseId must be positive (event " + event.eventId() + ")");
        }
    }
}
