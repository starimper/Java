package spring.sis1.persistence;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import spring.sis1.course.domain.Course;
import spring.sis1.course.domain.CourseRepository;
import spring.sis1.course.infra.CourseEntityMapper;
import spring.sis1.course.infra.JpaCourseRepository;
import spring.sis1.enrollment.domain.Enrollment;
import spring.sis1.enrollment.domain.EnrollmentRepository;
import spring.sis1.enrollment.domain.EnrollmentStatus;
import spring.sis1.enrollment.infra.EnrollmentEntityMapper;
import spring.sis1.enrollment.infra.JpaEnrollmentRepository;
import spring.sis1.enrollment.infra.outbox.OutboxMessage;
import spring.sis1.enrollment.infra.outbox.OutboxRepository;
import spring.sis1.notification.domain.Notification;
import spring.sis1.notification.domain.NotificationRepository;
import spring.sis1.notification.domain.ProcessedEvents;
import spring.sis1.notification.infra.JdbcNotificationRepository;
import spring.sis1.notification.infra.JdbcProcessedEvents;
import spring.sis1.shared.InvalidRequestException;
import spring.sis1.shared.paging.PageQuery;
import spring.sis1.shared.paging.PageResult;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Repository integration test against REAL PostgreSQL (a Testcontainers container, same major
 * version as production), not H2. Flyway migrates the empty container with V1 to V4 before the
 * tests run, so every run also tests the migrations, the seed data and the database constraints.
 *
 * Needs Docker running. Without Docker the test is skipped, not failed.
 * Every test runs in a transaction that is rolled back, so tests do not affect each other.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)   // do not swap in an embedded DB
@Testcontainers(disabledWithoutDocker = true)
@Import({JpaCourseRepository.class, JpaEnrollmentRepository.class,
        CourseEntityMapper.class, EnrollmentEntityMapper.class,
        JdbcProcessedEvents.class, JdbcNotificationRepository.class, OutboxRepository.class})
// application-dev.yml reads ${DB_PASSWORD}; the container supplies its own credentials, so any value will do
@TestPropertySource(properties = "DB_PASSWORD=not-used-in-tests")
class PersistenceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 9, 1, 9, 0);

    @Autowired
    CourseRepository courses;

    @Autowired
    EnrollmentRepository enrollments;

    @Autowired
    ProcessedEvents processedEvents;

    @Autowired
    OutboxRepository outbox;

    @Autowired
    NotificationRepository notifications;

    @Autowired
    EntityManager em;

    private Course newCourse(String code, int credits, int capacity) {
        return courses.save(Course.create(code, "Title of " + code, credits, capacity));
    }

    // ------------------------------------------------------------------ migrations and seed data

    @Test
    void flywayLoadedTheSeedDataAndEveryCounterMatchesItsActiveEnrollments() {
        PageResult<Course> all = courses.findAll(null, new PageQuery(0, 100, List.of()));

        assertEquals(8, all.totalElements());
        for (Course course : all.content()) {
            assertEquals(course.getEnrolledCount(),
                    enrollments.findActiveByCourse(course.getId()).size(),
                    "enrolled_count of " + course.getCode());
        }
    }

    @Test
    void seededCancelledEnrollmentIsReadBackAsCancelled() {
        Enrollment e = enrollments.findById(3).orElseThrow();

        assertEquals(EnrollmentStatus.CANCELLED, e.getStatus());
        assertEquals(1003L, e.getStudentId());
        assertEquals(0L, e.getVersion());
    }

    // ------------------------------------------------------------------ course repository

    @Test
    void aSavedCourseGetsAnIdAndCanBeFoundAgain() {
        Course saved = newCourse("TEST1001", 3, 10);

        assertNotNull(saved.getId());
        assertEquals("TEST1001", courses.findById(saved.getId()).orElseThrow().getCode());
        assertTrue(courses.existsByCode("TEST1001"));
        assertTrue(courses.existsById(saved.getId()));
    }

    @Test
    void theLastSeatCanBeTakenOnlyOnce() {
        Course course = newCourse("TEST1002", 3, 1);

        assertTrue(courses.reserveSeat(course.getId()));
        assertFalse(courses.reserveSeat(course.getId()));

        em.clear();   // a bulk UPDATE bypasses the persistence context, so re-read from the database
        assertEquals(1, courses.findById(course.getId()).orElseThrow().getEnrolledCount());
    }

    @Test
    void releasingASeatNeverGoesBelowZero() {
        Course course = newCourse("TEST1003", 3, 2);

        courses.releaseSeat(course.getId());

        em.clear();
        assertEquals(0, courses.findById(course.getId()).orElseThrow().getEnrolledCount());
    }

    @Test
    void filteredSortedPageComesBackInOrderWithTheRightTotal() {
        // seed: 7 of the 8 courses have at least 4 credits
        PageResult<Course> page = courses.findAll(4,
                new PageQuery(0, 3, List.of(new PageQuery.Order("credits", false))));

        assertEquals(7, page.totalElements());
        assertEquals(3, page.content().size());
        assertTrue(page.content().get(0).getCredits() >= page.content().get(1).getCredits());
        assertTrue(page.content().get(1).getCredits() >= page.content().get(2).getCredits());
        assertTrue(page.content().get(2).getCredits() >= 4);
    }

    @Test
    void sortingByAPropertyThatIsNotAllowedIsRejected() {
        PageQuery query = new PageQuery(0, 5, List.of(new PageQuery.Order("password", true)));

        assertThrows(InvalidRequestException.class, () -> courses.findAll(null, query));
    }

    // ------------------------------------------------------------------ enrollment repository and constraints

    @Test
    void theDatabaseRejectsASecondActiveEnrollmentOfTheSameStudentInTheSameCourse() {
        Course course = newCourse("TEST1004", 3, 10);
        enrollments.save(Enrollment.start(5001, course.getId(), NOW));

        assertThrows(DataIntegrityViolationException.class,
                () -> enrollments.save(Enrollment.start(5001, course.getId(), NOW)));
    }

    @Test
    void aCancelledEnrollmentDoesNotBlockANewActiveOne() {
        Course course = newCourse("TEST1005", 3, 10);
        Enrollment first = enrollments.save(Enrollment.start(5002, course.getId(), NOW));
        first.cancel();
        enrollments.save(first);

        Enrollment second = enrollments.save(Enrollment.start(5002, course.getId(), NOW));

        assertEquals(second.getId(), enrollments.findActive(5002, course.getId()).orElseThrow().getId());
    }

    @Test
    void aStaleCopyOfAnEnrollmentIsRejected() {
        Course course = newCourse("TEST1006", 3, 10);
        Enrollment saved = enrollments.save(Enrollment.start(5003, course.getId(), NOW));

        Enrollment copyA = enrollments.findById(saved.getId()).orElseThrow();
        Enrollment copyB = enrollments.findById(saved.getId()).orElseThrow();   // both at the same version

        copyA.cancel();
        enrollments.save(copyA);   // wins: the version moves on

        copyB.cancel();
        assertThrows(OptimisticLockingFailureException.class, () -> enrollments.save(copyB));
    }

    @Test
    void savingAnEnrollmentRaisesItsVersion() {
        Course course = newCourse("TEST1007", 3, 10);
        Enrollment saved = enrollments.save(Enrollment.start(5004, course.getId(), NOW));
        assertEquals(0L, saved.getVersion());

        saved.cancel();
        Enrollment updated = enrollments.save(saved);

        assertEquals(1L, updated.getVersion());
    }

    @Test
    void onlyActiveEnrollmentsAreListedForACourse() {
        Course course = newCourse("TEST1008", 3, 10);
        Enrollment a = enrollments.save(Enrollment.start(5005, course.getId(), NOW));
        Enrollment b = enrollments.save(Enrollment.start(5006, course.getId(), NOW));
        b.cancel();
        enrollments.save(b);

        List<Enrollment> active = enrollments.findActiveByCourse(course.getId());

        assertEquals(1, active.size());
        assertEquals(a.getId(), active.get(0).getId());
    }

    // ------------------------------------------------------------------ SIS 3: consumer tables (V3)

    @Test
    void anEventIdIsNewOnlyTheFirstTime() {
        UUID id = UUID.randomUUID();

        assertTrue(processedEvents.markIfNew(id));
        assertFalse(processedEvents.markIfNew(id));          // ON CONFLICT DO NOTHING -> 0 rows -> duplicate
        assertTrue(processedEvents.markIfNew(UUID.randomUUID()));
    }

    @Test
    void notificationsAreStoredAndListedNewestFirst() {
        Course course = newCourse("TEST1009", 3, 10);
        Instant now = Instant.parse("2026-11-17T10:00:00Z");

        Notification first = notifications.save(Notification.enrolled(6001, course.getId(), 1, now));
        Notification second = notifications.save(Notification.enrolled(6001, course.getId(), 2, now.plusSeconds(1)));
        notifications.save(Notification.enrolled(6002, course.getId(), 3, now));

        assertNotNull(first.id());
        assertTrue(second.id() > first.id());
        List<Notification> list = notifications.findByStudent(6001);
        assertEquals(2, list.size());
        assertEquals(second.id(), list.get(0).id());
        assertEquals(now.plusSeconds(1), list.get(0).createdAt());
        assertEquals("You are enrolled in course " + course.getId() + " (enrollment 2)", list.get(0).message());
    }

    @Test
    void aNotificationForAnUnknownCourseIsRejectedByTheForeignKey() {
        assertThrows(DataIntegrityViolationException.class, () ->
                notifications.save(Notification.enrolled(6003, 999_999, 1, Instant.now())));
    }

    @Test
    void outboxRowsAreReadOldestFirstAndDisappearOnceMarkedPublished() {
        outbox.add(UUID.randomUUID(), "enrollment.enrolled", "1", "{\"n\": 1}");
        outbox.add(UUID.randomUUID(), "enrollment.enrolled", "2", "{\"n\": 2}");

        List<OutboxMessage> waiting = outbox.lockUnpublished(50);

        assertEquals(2, waiting.size());
        assertEquals("1", waiting.get(0).key());
        assertEquals("2", waiting.get(1).key());
        assertTrue(waiting.get(0).id() < waiting.get(1).id());
        assertTrue(waiting.get(0).payload().contains("\"n\""));           // JSONB comes back as JSON text

        outbox.markPublished(waiting.get(0).id());

        List<OutboxMessage> left = outbox.lockUnpublished(50);
        assertEquals(1, left.size());
        assertEquals("2", left.get(0).key());
    }

    @Test
    void outboxLockUnpublishedRespectsTheBatchLimit() {
        for (int i = 0; i < 3; i++) {
            outbox.add(UUID.randomUUID(), "enrollment.enrolled", String.valueOf(i), "{}");
        }

        assertEquals(2, outbox.lockUnpublished(2).size());
    }

    @Test
    void theSameEventCannotBeWrittenToTheOutboxTwice() {
        UUID id = UUID.randomUUID();
        outbox.add(id, "enrollment.enrolled", "1", "{}");

        assertThrows(DataIntegrityViolationException.class, () -> outbox.add(id, "enrollment.enrolled", "1", "{}"));
    }
}
