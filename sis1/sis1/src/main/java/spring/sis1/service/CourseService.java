package spring.sis1.service;

import spring.sis1.domain.Course;
import spring.sis1.exception.NotFoundException;
import spring.sis1.repository.CourseRepository;
import org.springframework.stereotype.Service;

import java.util.List;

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

    public List<Course> list(Integer minCredits) {
        return courses.findAll(minCredits);
    }

    public Course create(Course course) {
        return courses.save(course);
    }
}