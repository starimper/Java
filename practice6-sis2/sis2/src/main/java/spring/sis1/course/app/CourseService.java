package spring.sis1.course.app;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import spring.sis1.course.domain.Course;
import spring.sis1.course.domain.CourseConflictException;
import spring.sis1.course.domain.CourseRepository;
import spring.sis1.shared.NotFoundException;
import spring.sis1.shared.config.CacheConfig;
import spring.sis1.shared.paging.PageQuery;
import spring.sis1.shared.paging.PageResult;

/** Application service: orchestrates use cases. The rules themselves live in Course. */
@Service
public class CourseService {

    private final CourseRepository courses;

    public CourseService(CourseRepository courses) {
        this.courses = courses;
    }

    /**
     * The read-heavy endpoint (GET /courses/{id}). Cached by id. The cached value is the immutable
     * domain Course, never a JPA entity. A NotFoundException is not cached (nothing is stored when
     * the method throws). Evicted by EnrollmentService whenever the seat counter changes.
     */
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
        // The domain object validates itself first; then we check the one rule that needs the store.
        Course course = Course.create(command.code(), command.title(), command.credits(), command.capacity());
        if (courses.existsByCode(course.getCode())) {
            throw new CourseConflictException("Course code " + course.getCode() + " already exists");
        }
        return courses.save(course);
    }
}
