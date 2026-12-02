package spring.sis1.course.app;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import spring.sis1.course.domain.Course;
import spring.sis1.course.domain.CourseConflictException;
import spring.sis1.shared.InvalidRequestException;
import spring.sis1.shared.NotFoundException;
import spring.sis1.shared.paging.PageQuery;
import spring.sis1.shared.paging.PageResult;
import spring.sis1.support.InMemoryCourseRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** No Spring context, no database: the service runs against the in-memory adapter. */
class CourseServiceTest {

    private InMemoryCourseRepository courses;
    private CourseService service;

    @BeforeEach
    void setUp() {
        courses = new InMemoryCourseRepository();
        service = new CourseService(courses);
    }

    @Test
    void createStoresTheCourseAndReturnsItWithAnId() {
        Course created = service.create(new CreateCourseCommand("INFT4999", "Capstone Project", 6, 20));

        assertNotNull(created.getId());
        assertEquals("INFT4999", created.getCode());
        assertEquals(0, created.getEnrolledCount());
        assertTrue(courses.existsByCode("INFT4999"));
    }

    @Test
    void createRejectsADuplicateCode() {
        courses.add("INFT3132", 5, 25, 0);

        assertThrows(CourseConflictException.class,
                () -> service.create(new CreateCourseCommand("INFT3132", "Same code again", 5, 10)));
    }

    @Test
    void createRejectsInvalidDataBeforeTouchingTheStore() {
        assertThrows(InvalidRequestException.class,
                () -> service.create(new CreateCourseCommand("INFT4999", "Capstone", 9, 20)));
        assertFalse(courses.existsByCode("INFT4999"));
    }

    @Test
    void findByIdThrowsNotFoundForAnUnknownCourse() {
        NotFoundException ex = assertThrows(NotFoundException.class, () -> service.findById(9999));

        assertEquals("Course 9999 not found", ex.getMessage());
    }

    @Test
    void listFiltersByMinimumCreditsAndPages() {
        courses.add("HUM1102", 3, 40, 0);
        courses.add("INFT3141", 4, 30, 0);
        courses.add("INFT3132", 5, 25, 0);
        courses.add("MATH1102", 4, 40, 0);

        PageResult<Course> page = service.list(4, new PageQuery(0, 2, List.of()));

        assertEquals(3, page.totalElements());   // three courses have >= 4 credits
        assertEquals(2, page.content().size());  // but a page holds two
    }

    @Test
    void listWithoutFilterReturnsEverything() {
        courses.add("HUM1102", 3, 40, 0);
        courses.add("INFT3132", 5, 25, 0);

        PageResult<Course> page = service.list(null, new PageQuery(0, 20, List.of()));

        assertEquals(2, page.totalElements());
    }
}
