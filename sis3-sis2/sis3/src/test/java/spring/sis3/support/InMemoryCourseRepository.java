package spring.sis3.support;

import spring.sis3.course.domain.Course;
import spring.sis3.course.domain.CourseRepository;
import spring.sis3.shared.paging.PageQuery;
import spring.sis3.shared.paging.PageResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * A second adapter for the CourseRepository port: a map instead of a database. It is what lets
 * the service tests run with no Spring context and no PostgreSQL. It enforces the same seat rule
 * as the real atomic UPDATE (never above capacity, never below 0).
 */
public class InMemoryCourseRepository implements CourseRepository {

    private final Map<Long, Course> store = new TreeMap<>();
    private long nextId = 1;

    /** Test helper: adds a course that already has some seats taken and returns its id. */
    public long add(String code, int credits, int capacity, int enrolled) {
        long id = nextId++;
        store.put(id, Course.restore(id, code, "Title of " + code, credits, capacity, enrolled));
        return id;
    }

    @Override
    public Optional<Course> findById(long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(long id) {
        return store.containsKey(id);
    }

    @Override
    public boolean existsByCode(String code) {
        return store.values().stream().anyMatch(c -> c.getCode().equals(code));
    }

    @Override
    public Course save(Course course) {
        long id = nextId++;
        Course saved = Course.restore(id, course.getCode(), course.getTitle(),
                course.getCredits(), course.getCapacity(), course.getEnrolledCount());
        store.put(id, saved);
        return saved;
    }

    @Override
    public PageResult<Course> findAll(Integer minCredits, PageQuery query) {
        List<Course> matching = new ArrayList<>(store.values().stream()
                .filter(c -> minCredits == null || c.getCredits() >= minCredits)
                .sorted(Comparator.comparing(Course::getId))
                .toList());
        int from = Math.min(query.page() * query.size(), matching.size());
        int to = Math.min(from + query.size(), matching.size());
        return new PageResult<>(matching.subList(from, to), matching.size());
    }

    @Override
    public boolean reserveSeat(long courseId) {
        Course c = store.get(courseId);
        if (c == null || c.getEnrolledCount() >= c.getCapacity()) {
            return false;
        }
        replaceCount(c, c.getEnrolledCount() + 1);
        return true;
    }

    @Override
    public void releaseSeat(long courseId) {
        Course c = store.get(courseId);
        if (c != null && c.getEnrolledCount() > 0) {
            replaceCount(c, c.getEnrolledCount() - 1);
        }
    }

    private void replaceCount(Course c, int count) {
        store.put(c.getId(), Course.restore(c.getId(), c.getCode(), c.getTitle(),
                c.getCredits(), c.getCapacity(), count));
    }
}
