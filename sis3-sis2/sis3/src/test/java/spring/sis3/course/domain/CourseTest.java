package spring.sis3.course.domain;

import org.junit.jupiter.api.Test;
import spring.sis3.shared.InvalidRequestException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Plain JUnit: the domain has no Spring and no database, so nothing to start. */
class CourseTest {

    @Test
    void newCourseHasNoIdAndNoSeatsTaken() {
        Course course = Course.create("INFT3132", "Backend Framework. Spring", 5, 25);

        assertNull(course.getId());
        assertEquals(0, course.getEnrolledCount());
    }

    @Test
    void restoreKeepsEveryValueOfAStoredCourse() {
        Course course = Course.restore(7, "INFT4501", "Cloud Native Systems", 5, 2, 2);

        assertEquals(7L, course.getId());
        assertEquals("INFT4501", course.getCode());
        assertEquals(2, course.getCapacity());
        assertEquals(2, course.getEnrolledCount());
    }

    @Test
    void creditsOutsideOneToSixAreRejected() {
        assertThrows(InvalidRequestException.class, () -> Course.create("INFT3132", "Title", 0, 25));
        assertThrows(InvalidRequestException.class, () -> Course.create("INFT3132", "Title", 7, 25));
        assertEquals(6, Course.create("INFT3132", "Title", 6, 25).getCredits());
    }

    @Test
    void capacityMustBePositive() {
        assertThrows(InvalidRequestException.class, () -> Course.create("INFT3132", "Title", 5, 0));
        assertThrows(InvalidRequestException.class, () -> Course.create("INFT3132", "Title", 5, -3));
    }

    @Test
    void codeAndTitleMustNotBeBlankOrTooLong() {
        assertThrows(InvalidRequestException.class, () -> Course.create(" ", "Title", 5, 25));
        assertThrows(InvalidRequestException.class, () -> Course.create(null, "Title", 5, 25));
        assertThrows(InvalidRequestException.class, () -> Course.create("A".repeat(17), "Title", 5, 25));
        assertThrows(InvalidRequestException.class, () -> Course.create("INFT3132", "", 5, 25));
        assertThrows(InvalidRequestException.class, () -> Course.create("INFT3132", "T".repeat(151), 5, 25));
    }
}
