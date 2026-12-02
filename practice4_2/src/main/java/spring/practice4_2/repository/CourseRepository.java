package spring.practice4_2.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import spring.practice4_2.domain.Course;

public interface CourseRepository extends JpaRepository<Course, Long> {

    boolean existsByCode(String code);

    Page<Course> findByCreditsGreaterThanEqual(int minCredits, Pageable pageable);

    @Modifying
    @Query("update Course c set c.enrolledCount = c.enrolledCount + 1 "
         + "where c.id = :id and c.enrolledCount < c.capacity")
    int reserveSeat(@Param("id") long id);

    @Modifying
    @Query("update Course c set c.enrolledCount = c.enrolledCount - 1 "
         + "where c.id = :id and c.enrolledCount > 0")
    int releaseSeat(@Param("id") long id);
}
