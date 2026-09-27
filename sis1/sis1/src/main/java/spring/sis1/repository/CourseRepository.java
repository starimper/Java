package spring.sis1.repository;

import spring.sis1.domain.Course;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Repository
public class CourseRepository {

    private final Map<Long, Course> courses = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public CourseRepository() {
        save(new Course(0, "INFT3132", "Backend Framework. Spring", 5, 3));
        save(new Course(0, "INFT2201", "Data Structures and Algorithms", 5, 2));
        save(new Course(0, "HUM1102", "Philosophy of Science and Technology", 3, 5));
    }

    public Course save(Course course) {
        long id = course.getId() == 0 ? sequence.incrementAndGet() : course.getId();
        Course stored = new Course(id, course.getCode(), course.getTitle(), course.getCredits(), course.getCapacity());
        courses.put(id, stored);
        return stored;
    }

    public Optional<Course> findById(long id) {
        return Optional.ofNullable(courses.get(id));
    }

    public List<Course> findAll(Integer minCredits) {
        return courses.values().stream()
                .filter(c -> minCredits == null || c.getCredits() >= minCredits)
                .sorted((a, b) -> Long.compare(a.getId(), b.getId()))
                .toList();
    }

    public boolean existsById(long id) {
        return courses.containsKey(id);
    }
}
