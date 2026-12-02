package spring.sis1.course.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataCourseRepository extends JpaRepository<CourseEntity, Long> {

    boolean existsByCode(String code);

    Page<CourseEntity> findByCreditsGreaterThanEqual(int minCredits, Pageable pageable);

    @Modifying
    @Query("update CourseEntity c set c.enrolledCount = c.enrolledCount + 1 "
         + "where c.id = :id and c.enrolledCount < c.capacity")
    int reserveSeat(@Param("id") long id);

    @Modifying
    @Query("update CourseEntity c set c.enrolledCount = c.enrolledCount - 1 "
         + "where c.id = :id and c.enrolledCount > 0")
    int releaseSeat(@Param("id") long id);
}
