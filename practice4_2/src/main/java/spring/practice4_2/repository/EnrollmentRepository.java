package spring.practice4_2.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import spring.practice4_2.domain.Enrollment;
import spring.practice4_2.domain.EnrollmentStatus;

import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    Optional<Enrollment> findFirstByStudentIdAndCourse_IdAndStatus(
            Long studentId, Long courseId, EnrollmentStatus status);

    @Query("select e from Enrollment e join fetch e.course where e.id = :id")
    Optional<Enrollment> findWithCourseById(@Param("id") long id);

    @Query("select e from Enrollment e join fetch e.course "
         + "where e.course.id = :courseId and e.status = :status")
    List<Enrollment> findActiveByCourse(@Param("courseId") long courseId,
                                         @Param("status") EnrollmentStatus status);
}
