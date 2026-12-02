package spring.practice4_2.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import spring.practice4_2.domain.Course;
import spring.practice4_2.exception.CourseConflictException;
import spring.practice4_2.exception.NotFoundException;
import spring.practice4_2.repository.CourseRepository;

@Service
public class CourseService {

    private final CourseRepository courses;

    public CourseService(CourseRepository courses) {
        this.courses = courses;
    }

    public Course findById(long id) {
        return courses.findById(id)
                .orElseThrow(() -> new NotFoundException("Course " + id + " not found"));
    }

    @Transactional(readOnly = true)
    public Page<Course> list(Integer minCredits, Pageable pageable) {
        Sort sort = pageable.getSort().getOrderFor("id") == null
                ? pageable.getSort().and(Sort.by("id"))
                : pageable.getSort();
        Pageable stable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
        return minCredits == null
                ? courses.findAll(stable)
                : courses.findByCreditsGreaterThanEqual(minCredits, stable);
    }

    @Transactional
    public Course create(String code, String title, int credits, int capacity) {
        if (courses.existsByCode(code)) {
            throw new CourseConflictException("Course code " + code + " already exists");
        }
        return courses.save(new Course(code, title, credits, capacity));
    }
}
