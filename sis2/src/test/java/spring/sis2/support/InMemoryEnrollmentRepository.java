package spring.sis2.support;

import spring.sis2.enrollment.domain.Enrollment;
import spring.sis2.enrollment.domain.EnrollmentRepository;
import spring.sis2.enrollment.domain.EnrollmentStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;


public class InMemoryEnrollmentRepository implements EnrollmentRepository {

    private final Map<Long, Enrollment> store = new TreeMap<>();
    private long nextId = 1;

    @Override
    public Optional<Enrollment> findById(long id) {
        return Optional.ofNullable(store.get(id)).map(InMemoryEnrollmentRepository::copy);
    }

    @Override
    public Optional<Enrollment> findActive(long studentId, long courseId) {
        return store.values().stream()
                .filter(e -> e.getStudentId() == studentId && e.getCourseId() == courseId && e.isActive())
                .findFirst()
                .map(InMemoryEnrollmentRepository::copy);
    }

    @Override
    public List<Enrollment> findActiveByCourse(long courseId) {
        return store.values().stream()
                .filter(e -> e.getCourseId() == courseId && e.isActive())
                .map(InMemoryEnrollmentRepository::copy)
                .toList();
    }

    @Override
    public Enrollment save(Enrollment enrollment) {
        long id = enrollment.getId() != null ? enrollment.getId() : nextId++;
        Enrollment saved = Enrollment.restore(id, enrollment.getStudentId(), enrollment.getCourseId(),
                enrollment.getEnrolledAt(), enrollment.getStatus(), enrollment.getVersion() + 1);
        store.put(id, saved);
        return copy(saved);
    }

    public Enrollment add(long studentId, long courseId, EnrollmentStatus status) {
        long id = nextId++;
        Enrollment e = Enrollment.restore(id, studentId, courseId,
                LocalDateTime.of(2026, 9, 1, 9, 0), status, 0);
        store.put(id, e);
        return copy(e);
    }

    private static Enrollment copy(Enrollment e) {
        return Enrollment.restore(e.getId(), e.getStudentId(), e.getCourseId(),
                e.getEnrolledAt(), e.getStatus(), e.getVersion());
    }
}
