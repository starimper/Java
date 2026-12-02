package spring.sis3.notification.app;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import spring.sis3.enrollment.domain.StudentEnrolled;
import spring.sis3.notification.domain.InvalidEnrollmentEventException;
import spring.sis3.notification.domain.Notification;
import spring.sis3.notification.domain.NotificationRepository;
import spring.sis3.notification.domain.ProcessedEvents;

import java.time.Clock;
import java.util.List;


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
