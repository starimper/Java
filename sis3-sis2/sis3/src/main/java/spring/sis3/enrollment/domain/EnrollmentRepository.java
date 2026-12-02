package spring.sis3.enrollment.domain;

import java.util.List;
import java.util.Optional;

/** Port, one per aggregate root. Implemented in the infra layer. */
public interface EnrollmentRepository {

    Optional<Enrollment> findById(long id);

    /** The active (ENROLLED) enrollment of this student in this course, if there is one. */
    Optional<Enrollment> findActive(long studentId, long courseId);

    List<Enrollment> findActiveByCourse(long courseId);

    /**
     * Inserts (id == null) or updates. An update of a stale copy throws
     * OptimisticLockingFailureException, and the unique index on active enrollments throws
     * DataIntegrityViolationException: both are mapped to 409 in the web layer.
     */
    Enrollment save(Enrollment enrollment);
}
