package spring.sis3.schedule.app;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import spring.sis3.course.app.CourseService;
import spring.sis3.course.domain.Course;
import spring.sis3.schedule.domain.CourseSchedule;
import spring.sis3.schedule.domain.ScheduleProvider;
import spring.sis3.schedule.domain.ScheduleUnavailableException;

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
