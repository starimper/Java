package spring.sis3.schedule.app;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import spring.sis3.course.app.CourseService;
import spring.sis3.schedule.domain.CourseSchedule;
import spring.sis3.schedule.domain.ScheduleProvider;
import spring.sis3.schedule.domain.ScheduleUnavailableException;
import spring.sis3.shared.NotFoundException;
import spring.sis3.support.InMemoryCourseRepository;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** No Spring, no network: the remote service is a lambda that works, fails or records what it was asked. */
class ScheduleServiceTest {

    private InMemoryCourseRepository repository;
    private CourseService courses;
    private long courseId;

    @BeforeEach
    void setUp() {
        repository = new InMemoryCourseRepository();
        courses = new CourseService(repository);
        courseId = repository.add("INFT3132", 5, 25, 0);
    }

    @Test
    void returnsTheRemoteScheduleWhenTheServiceWorks() {
        CourseSchedule remote = CourseSchedule.of("INFT3132",
                List.of(new CourseSchedule.Session("MONDAY", "10:00", "11:50", "435")));
        ScheduleService service = new ScheduleService(courses, code -> remote);

        CourseSchedule result = service.forCourse(courseId);

        assertTrue(result.available());
        assertEquals(1, result.sessions().size());
    }

    @Test
    void asksTheRemoteServiceForTheCodeOfTheCourse() {
        AtomicReference<String> asked = new AtomicReference<>();
        ScheduleService service = new ScheduleService(courses, code -> {
            asked.set(code);
            return CourseSchedule.of(code, List.of());
        });

        service.forCourse(courseId);

        assertEquals("INFT3132", asked.get());
    }

    @Test
    void fallsBackToAnUnavailableScheduleWhenTheRemoteServiceFails() {
        ScheduleProvider down = code -> {
            throw new ScheduleUnavailableException("connection refused", null);
        };
        ScheduleService service = new ScheduleService(courses, down);

        CourseSchedule result = service.forCourse(courseId);

        assertFalse(result.available());
        assertEquals("INFT3132", result.courseCode());
        assertTrue(result.sessions().isEmpty());
    }

    @Test
    void anUnknownCourseIsNotFoundAndTheRemoteServiceIsNeverCalled() {
        AtomicReference<String> asked = new AtomicReference<>();
        ScheduleService service = new ScheduleService(courses, code -> {
            asked.set(code);
            return CourseSchedule.of(code, List.of());
        });

        assertThrows(NotFoundException.class, () -> service.forCourse(999));
        assertNull(asked.get());
    }

    @Test
    void onlyTheExpectedRemoteFailureIsSwallowed() {
        ScheduleProvider broken = code -> {
            throw new IllegalStateException("a bug of ours, not a remote failure");
        };
        ScheduleService service = new ScheduleService(courses, broken);

        assertThrows(IllegalStateException.class, () -> service.forCourse(courseId));
    }
}
