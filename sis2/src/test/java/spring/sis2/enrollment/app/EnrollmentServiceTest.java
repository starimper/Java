package spring.sis2.enrollment.app;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import spring.sis2.enrollment.domain.Enrollment;
import spring.sis2.enrollment.domain.EnrollmentConflictException;
import spring.sis2.enrollment.domain.EnrollmentStatus;
import spring.sis2.shared.NotFoundException;
import spring.sis2.support.InMemoryCourseRepository;
import spring.sis2.support.InMemoryEnrollmentRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnrollmentServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-09-01T09:00:00Z"), ZoneOffset.UTC);

    private InMemoryCourseRepository courses;
    private InMemoryEnrollmentRepository enrollments;
    private EnrollmentService service;
    private long openCourse;
    private long tinyCourse;

    @BeforeEach
    void setUp() {
        courses = new InMemoryCourseRepository();
        enrollments = new InMemoryEnrollmentRepository();
        service = new EnrollmentService(enrollments, courses, CLOCK);
        openCourse = courses.add("INFT3132", 5, 25, 0);
        tinyCourse = courses.add("INFT4501", 5, 2, 2);
    }

    private int seatsTaken(long courseId) {
        return courses.findById(courseId).orElseThrow().getEnrolledCount();
    }

    @Test
    void enrollCreatesAnActiveEnrollmentAndTakesASeat() {
        Enrollment e = service.enroll(new EnrollStudentCommand(1001, openCourse));

        assertNotNull(e.getId());
        assertEquals(EnrollmentStatus.ENROLLED, e.getStatus());
        assertEquals(LocalDateTime.of(2026, 9, 1, 9, 0), e.getEnrolledAt());   // from the fixed clock
        assertEquals(1, seatsTaken(openCourse));
    }

    @Test
    void enrollInAnUnknownCourseIsNotFound() {
        assertThrows(NotFoundException.class, () -> service.enroll(new EnrollStudentCommand(1001, 9999)));
    }

    @Test
    void enrollTwiceInTheSameCourseIsAConflictAndTakesNoSecondSeat() {
        Enrollment first = service.enroll(new EnrollStudentCommand(1001, openCourse));

        EnrollmentConflictException ex = assertThrows(EnrollmentConflictException.class,
                () -> service.enroll(new EnrollStudentCommand(1001, openCourse)));

        assertEquals("ALREADY_ENROLLED", ex.reason());
        assertEquals(first.getId(), ex.conflictingEnrollmentId());
        assertEquals(1, seatsTaken(openCourse));
    }

    @Test
    void enrollInAFullCourseIsAConflictAndStoresNothing() {
        EnrollmentConflictException ex = assertThrows(EnrollmentConflictException.class,
                () -> service.enroll(new EnrollStudentCommand(3001, tinyCourse)));

        assertEquals("COURSE_FULL", ex.reason());
        assertEquals(2, seatsTaken(tinyCourse));
        assertEquals(0, service.listActiveByCourse(tinyCourse).size());
    }


    @Test
    void cancelReleasesTheSeat() {
        Enrollment e = service.enroll(new EnrollStudentCommand(1001, openCourse));

        service.cancel(e.getId());

        assertEquals(EnrollmentStatus.CANCELLED, service.findById(e.getId()).getStatus());
        assertEquals(0, seatsTaken(openCourse));
    }

    @Test
    void cancellingTwiceIsAConflictAndReleasesNoSecondSeat() {
        service.enroll(new EnrollStudentCommand(1002, openCourse));
        Enrollment e = service.enroll(new EnrollStudentCommand(1001, openCourse));
        service.cancel(e.getId());

        EnrollmentConflictException ex = assertThrows(EnrollmentConflictException.class,
                () -> service.cancel(e.getId()));

        assertEquals("ALREADY_CANCELLED", ex.reason());
        assertEquals(1, seatsTaken(openCourse));   // student 1002 still holds a seat
    }

    @Test
    void cancelOfAnUnknownEnrollmentIsNotFound() {
        assertThrows(NotFoundException.class, () -> service.cancel(9999));
    }


    @Test
    void settingTheSameStatusChangesNothing() {
        Enrollment e = service.enroll(new EnrollStudentCommand(1001, openCourse));

        Enrollment result = service.updateStatus(e.getId(), EnrollmentStatus.ENROLLED);

        assertEquals(EnrollmentStatus.ENROLLED, result.getStatus());
        assertEquals(1, seatsTaken(openCourse));
    }

    @Test
    void reEnrollingACancelledEnrollmentTakesASeatAgain() {
        Enrollment e = service.enroll(new EnrollStudentCommand(1001, openCourse));
        service.cancel(e.getId());

        Enrollment result = service.updateStatus(e.getId(), EnrollmentStatus.ENROLLED);

        assertEquals(EnrollmentStatus.ENROLLED, result.getStatus());
        assertEquals(1, seatsTaken(openCourse));
    }

    @Test
    void reEnrollingIsRejectedWhenTheStudentAlreadyHoldAnotherActiveEnrollment() {
        Enrollment old = enrollments.add(1003, openCourse, EnrollmentStatus.CANCELLED);
        service.enroll(new EnrollStudentCommand(1003, openCourse));   // a new active one

        EnrollmentConflictException ex = assertThrows(EnrollmentConflictException.class,
                () -> service.updateStatus(old.getId(), EnrollmentStatus.ENROLLED));

        assertEquals("ALREADY_ENROLLED", ex.reason());
        assertEquals(1, seatsTaken(openCourse));
    }

    @Test
    void reEnrollingIntoAFullCourseIsRejectedAndTheEnrollmentStaysCancelled() {
        Enrollment old = enrollments.add(8, tinyCourse, EnrollmentStatus.CANCELLED);

        EnrollmentConflictException ex = assertThrows(EnrollmentConflictException.class,
                () -> service.updateStatus(old.getId(), EnrollmentStatus.ENROLLED));

        assertEquals("COURSE_FULL", ex.reason());
        assertEquals(EnrollmentStatus.CANCELLED, service.findById(old.getId()).getStatus());
    }

    @Test
    void liskactivebycourseac

    @Test
    void listActiveByCourseOfAnUnknownCourseIsNotFound() {
        assertThrows(NotFoundException.class, () -> service.listActiveByCourse(9999));
    }

    @Test
    void findByIdOfAnUnknownEnrollmentIsNotFound() {
        NotFoundException ex = assertThrows(NotFoundException.class, () -> service.findById(9999));

        assertEquals("Enrollment 9999 not found", ex.getMessage());
    }
}
