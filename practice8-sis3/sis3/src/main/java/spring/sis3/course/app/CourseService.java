package spring.sis3.course.app;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import spring.sis3.course.domain.Course;
import spring.sis3.course.domain.CourseConflictException;
import spring.sis3.course.domain.CourseRepository;
import spring.sis3.shared.NotFoundException;
import spring.sis3.shared.config.CacheConfig;
import spring.sis3.shared.paging.PageQuery;
import spring.sis3.shared.paging.PageResult;

@Service
public class CourseService {

    private final CourseRepository courses;

    public CourseService(CourseRepository courses) {
        this.courses = courses;
    }

    @Cacheable(cacheNames = CacheConfig.COURSES, key = "#id")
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
