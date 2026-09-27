package spring.sis1.repository;

import spring.sis1.domain.Enrollment;
import spring.sis1.domain.EnrollmentStatus;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Repository
public class EnrollmentRepository {

    private final Map<Long, Enrollment> enrollments = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public Enrollment save(Enrollment enrollment) {
        long id = enrollment.getId() == 0 ? sequence.incrementAndGet() : enrollment.getId();
        Enrollment stored = new Enrollment(id, enrollment.getStudentId(), enrollment.getCourseId(),
                enrollment.getEnrolledAt(), enrollment.getStatus());
        enrollments.put(id, stored);
        return stored;
    }

    public Optional<Enrollment> findById(long id) {
        return Optional.ofNullable(enrollments.get(id));
    }

    public List<Enrollment> findActiveByCourseId(long courseId) {
        return enrollments.values().stream()
                .filter(e -> e.getCourseId() == courseId)
                .filter(e -> e.getStatus() == EnrollmentStatus.ENROLLED)
                .toList();
    }

    public Optional<Enrollment> findActiveByStudentAndCourse(long studentId, long courseId) {
        return enrollments.values().stream()
                .filter(e -> e.getStudentId() == studentId)
                .filter(e -> e.getCourseId() == courseId)
                .filter(e -> e.getStatus() == EnrollmentStatus.ENROLLED)
                .findFirst();
    }
}