package spring.practice4.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import spring.practice4.domain.Enrollment;
import spring.practice4.domain.EnrollmentStatus;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    Optional<Enrollment> findFirstByStudentIdAndCourse_IdAndStatus(
            Long studentId, Long courseId, EnrollmentStatus status);

    @Query("select e from Enrollment e join fetch e.course c "
         + "where c.id = :courseId and e.status = :status")
    List<Enrollment> findActiveByCourse(@Param("courseId") long courseId,
                                         @Param("status") EnrollmentStatus status);
}
