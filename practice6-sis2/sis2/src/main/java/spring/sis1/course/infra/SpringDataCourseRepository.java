package spring.sis1.course.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** The Spring Data interface from week 5, now an implementation detail of JpaCourseRepository. */
public interface SpringDataCourseRepository extends JpaRepository<CourseEntity, Long> {

    boolean existsByCode(String code);

    Page<CourseEntity> findByCreditsGreaterThanEqual(int minCredits, Pageable pageable);

    // Atomic: the WHERE clause re-checks capacity in the same statement. Returns 1 if a seat was
    // taken, 0 if the course was full.
    // No clearAutomatically: it would detach entities that are managed in the same transaction.
    // Note that a bulk UPDATE bypasses the persistence context, so a CourseEntity loaded earlier
    // in the same transaction still shows the old counter; callers use fresh reads (new transaction).
    @Modifying
    @Query("update CourseEntity c set c.enrolledCount = c.enrolledCount + 1 "
         + "where c.id = :id and c.enrolledCount < c.capacity")
    int reserveSeat(@Param("id") long id);

    // Mirror of reserveSeat; guarded at 0 so the counter can never go negative.
    @Modifying
    @Query("update CourseEntity c set c.enrolledCount = c.enrolledCount - 1 "
         + "where c.id = :id and c.enrolledCount > 0")
    int releaseSeat(@Param("id") long id);
}
