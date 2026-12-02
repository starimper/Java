package spring.sis1.schedule.app;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import spring.sis1.course.app.CourseService;
import spring.sis1.course.domain.Course;
import spring.sis1.schedule.domain.CourseSchedule;
import spring.sis1.schedule.domain.ScheduleProvider;
import spring.sis1.schedule.domain.ScheduleUnavailableException;

/**
 * Use case "show the schedule of a course". The local part (does the course exist?) is strict: an unknown
 * course is a 404. The remote part is best-effort: if the schedule service fails, the answer degrades to
 * "schedule unavailable" instead of failing the whole request.
 *
 * <p>Deliberately NOT @Transactional: the database transaction of CourseService.findById is already over
 * when the remote call starts, so a slow remote service never holds a database connection.
 */
@Service
public class ScheduleService {

    private static final Logger log = LoggerFactory.getLogger(ScheduleService.class);

    private final CourseService courses;
    private final ScheduleProvider provider;

    public ScheduleService(CourseService courses, ScheduleProvider provider) {
        this.courses = courses;
        this.provider = provider;
    }

    public CourseSchedule forCourse(long courseId) {
        Course course = courses.findById(courseId);          // NotFoundException -> 404, never a fallback
        try {
            return provider.fetch(course.getCode());
        } catch (ScheduleUnavailableException ex) {
            log.warn("Schedule service unavailable for {}: {}", course.getCode(), ex.getMessage());
            return CourseSchedule.unavailable(course.getCode());   // honest fallback, flagged available=false
        }
    }
}
