package spring.sis1.enrollment.infra;

import org.springframework.stereotype.Repository;
import spring.sis1.enrollment.domain.Enrollment;
import spring.sis1.enrollment.domain.EnrollmentRepository;
import spring.sis1.enrollment.domain.EnrollmentStatus;

import java.util.List;
import java.util.Optional;

/** Adapter: implements the domain port with Spring Data JPA. */
@Repository
public class JpaEnrollmentRepository implements EnrollmentRepository {

    private final SpringDataEnrollmentRepository jpa;
    private final EnrollmentEntityMapper mapper;

    public JpaEnrollmentRepository(SpringDataEnrollmentRepository jpa, EnrollmentEntityMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<Enrollment> findById(long id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<Enrollment> findActive(long studentId, long courseId) {
        return jpa.findFirstByStudentIdAndCourseIdAndStatus(studentId, courseId, EnrollmentStatus.ENROLLED)
                .map(mapper::toDomain);
    }

    @Override
    public List<Enrollment> findActiveByCourse(long courseId) {
        return jpa.findByCourseIdAndStatusOrderByIdAsc(courseId, EnrollmentStatus.ENROLLED).stream()
                .map(mapper::toDomain)
                .toList();
    }

    // saveAndFlush: the INSERT/UPDATE runs now, so a version conflict or a unique-index violation
    // surfaces here, and the returned entity already carries the new version.
    // An entity with an id is merged against the stored row, and a stale version is rejected.
    @Override
    public Enrollment save(Enrollment enrollment) {
        return mapper.toDomain(jpa.saveAndFlush(mapper.toEntity(enrollment)));
    }
}
