package spring.sis3.enrollment.infra;

import org.springframework.data.jpa.repository.JpaRepository;
import spring.sis3.enrollment.domain.EnrollmentStatus;

import java.util.List;
import java.util.Optional;

public interface SpringDataEnrollmentRepository extends JpaRepository<EnrollmentEntity, Long> {

    Optional<EnrollmentEntity> findFirstByStudentIdAndCourseIdAndStatus(
            Long studentId, Long courseId, EnrollmentStatus status);

    List<EnrollmentEntity> findByCourseIdAndStatusOrderByIdAsc(Long courseId, EnrollmentStatus status);
}
