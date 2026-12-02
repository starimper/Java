package spring.sis2.course.app;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import spring.sis2.course.domain.Course;
import spring.sis2.course.domain.CourseConflictException;
import spring.sis2.course.domain.CourseRepository;
import spring.sis2.shared.NotFoundException;
import spring.sis2.shared.paging.PageQuery;
import spring.sis2.shared.paging.PageResult;

@Service
public class CourseService {

    private final CourseRepository courses;

    public CourseService(CourseRepository courses) {
        this.courses = courses;
    }

    @Transactional(readOnly = true)
    public Course findById(long id) {
        return courses.findById(id)
                .orElseThrow(() -> new NotFoundException("Course " + id + " not found"));
    }

    @Transactional(readOnly = true)
    public PageResult<Course> list(Integer minCredits, PageQuery query) {
        return courses.findAll(minCredits, query);
    }

    @Transactional
    public Course create(CreateCourseCommand command) {
        Course course = Course.create(command.code(), command.title(), command.credits(), command.capacity());
        if (courses.existsByCode(course.getCode())) {
            throw new CourseConflictException("Course code " + course.getCode() + " already exists");
        }
        return courses.save(course);
    }
}
