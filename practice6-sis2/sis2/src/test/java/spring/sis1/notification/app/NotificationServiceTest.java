package spring.sis1.notification.app;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import spring.sis1.enrollment.domain.StudentEnrolled;
import spring.sis1.notification.domain.InvalidEnrollmentEventException;
import spring.sis1.notification.domain.Notification;
import spring.sis1.support.InMemoryNotificationRepository;
import spring.sis1.support.InMemoryProcessedEvents;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The idempotent consumer logic, with in-memory adapters: no Spring, no Kafka, no database. */
class NotificationServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-17T10:00:00Z"), ZoneOffset.UTC);

    private InMemoryProcessedEvents processed;
    private InMemoryNotificationRepository notifications;
    private NotificationService service;

    @BeforeEach
    void setUp() {
        processed = new InMemoryProcessedEvents();
        notifications = new InMemoryNotificationRepository();
        service = new NotificationService(processed, notifications, CLOCK);
    }

    private static StudentEnrolled event(UUID id, long enrollmentId, long studentId, long courseId) {
        return new StudentEnrolled(id, 1, enrollmentId, studentId, courseId, Instant.parse("2026-11-17T09:59:00Z"));
    }

    @Test
    void aNewEventCreatesOneNotification() {
        boolean handled = service.handle(event(UUID.randomUUID(), 12, 77, 1));

        assertTrue(handled);
        List<Notification> list = service.listForStudent(77);
        assertEquals(1, list.size());
        assertEquals(1, list.get(0).courseId());
        assertEquals("You are enrolled in course 1 (enrollment 12)", list.get(0).message());
        assertEquals(CLOCK.instant(), list.get(0).createdAt());
    }

    @Test
    void theSameEventDeliveredTwiceIsHandledOnce() {
        UUID id = UUID.randomUUID();

        assertTrue(service.handle(event(id, 12, 77, 1)));
        assertFalse(service.handle(event(id, 12, 77, 1)));      // a duplicate, e.g. after a redelivery
        assertFalse(service.handle(event(id, 12, 77, 1)));

        assertEquals(1, notifications.count());
        assertEquals(1, processed.size());
    }

    @Test
    void differentEventsForTheSameStudentAreAllHandled() {
        service.handle(event(UUID.randomUUID(), 12, 77, 1));
        service.handle(event(UUID.randomUUID(), 13, 77, 2));

        List<Notification> list = service.listForStudent(77);
        assertEquals(2, list.size());
        assertEquals(2, list.get(0).courseId());                 // newest first
    }

    @Test
    void aPoisonEventIsRejectedAndLeavesNoTrace() {
        assertThrows(InvalidEnrollmentEventException.class, () -> service.handle(event(UUID.randomUUID(), 12, 0, 1)));
        assertThrows(InvalidEnrollmentEventException.class, () -> service.handle(event(UUID.randomUUID(), -1, 77, 1)));
        assertThrows(InvalidEnrollmentEventException.class, () -> service.handle(event(UUID.randomUUID(), 12, 77, 0)));
        assertThrows(InvalidEnrollmentEventException.class, () -> service.handle(event(null, 12, 77, 1)));
        assertThrows(InvalidEnrollmentEventException.class, () -> service.handle(null));

        assertEquals(0, notifications.count());
        assertEquals(0, processed.size());                       // not remembered either: it can be replayed once fixed
    }

    @Test
    void aStudentSeesOnlyTheirOwnNotifications() {
        service.handle(event(UUID.randomUUID(), 12, 77, 1));

        assertTrue(service.listForStudent(78).isEmpty());
    }
}
