package spring.practice4.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import spring.practice4.domain.Course;
import spring.practice4.exception.CourseConflictException;
import spring.practice4.exception.NotFoundException;
import spring.practice4.repository.CourseRepository;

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
    public Page<Course> list(Integer minCredits, Pageable pageable) {
        return minCredits == null
                ? courses.findAll(pageable)
                : courses.findByCreditsGreaterThanEqual(minCredits, pageable);
    }

    @Transactional
    public Course create(String code, String title, int credits, int capacity) {
        if (courses.existsByCode(code)) {
            throw new CourseConflictException("Course code " + code + " already exists");
        }
        return courses.save(new Course(code, title, credits, capacity));
    }
}
