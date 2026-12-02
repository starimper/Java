package spring.sis1.enrollment.domain;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository {

    Optional<Enrollment> findById(long id);

    Optional<Enrollment> findActive(long studentId, long courseId);

    List<Enrollment> findActiveByCourse(long courseId);

    Enrollment save(Enrollment enrollment);
}
