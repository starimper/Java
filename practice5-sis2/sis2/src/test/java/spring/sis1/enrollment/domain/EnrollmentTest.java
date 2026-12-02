package spring.sis1.enrollment.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The status rules live in Enrollment, so they are tested here with plain JUnit. */
class EnrollmentTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 9, 1, 9, 0);

    @Test
    void startedEnrollmentIsActiveAndHasNoIdYet() {
        Enrollment e = Enrollment.start(1001, 1, NOW);

        assertNull(e.getId());
        assertEquals(EnrollmentStatus.ENROLLED, e.getStatus());
        assertTrue(e.isActive());
        assertEquals(NOW, e.getEnrolledAt());
    }

    @Test
    void cancelMovesAnActiveEnrollmentToCancelled() {
        Enrollment e = Enrollment.restore(5, 1001, 1, NOW, EnrollmentStatus.ENROLLED, 0);

        e.cancel();

        assertEquals(EnrollmentStatus.CANCELLED, e.getStatus());
        assertFalse(e.isActive());
    }

    @Test
    void cancellingTwiceIsAConflict() {
        Enrollment e = Enrollment.restore(5, 1001, 1, NOW, EnrollmentStatus.CANCELLED, 1);

        EnrollmentConflictException ex = assertThrows(EnrollmentConflictException.class, e::cancel);

        assertEquals("ALREADY_CANCELLED", ex.reason());
    }

    @Test
    void activateBringsACancelledEnrollmentBack() {
        Enrollment e = Enrollment.restore(5, 1001, 1, NOW, EnrollmentStatus.CANCELLED, 1);

        e.activate();

        assertTrue(e.isActive());
    }

    @Test
    void activatingAnActiveEnrollmentIsAConflict() {
        Enrollment e = Enrollment.restore(5, 1001, 1, NOW, EnrollmentStatus.ENROLLED, 0);

        EnrollmentConflictException ex = assertThrows(EnrollmentConflictException.class, e::activate);

        assertEquals("ALREADY_ENROLLED", ex.reason());
        assertEquals(5L, ex.conflictingEnrollmentId());
    }
}
