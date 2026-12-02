package spring.sis1.course.domain;

import spring.sis1.shared.paging.PageQuery;
import spring.sis1.shared.paging.PageResult;

import java.util.Optional;

/**
 * Port: what the application needs from "a store of courses". The domain defines it, the
 * infra layer implements it (JpaCourseRepository). Nothing here knows about JPA.
 */
public interface CourseRepository {

    Optional<Course> findById(long id);

    boolean existsById(long id);

    boolean existsByCode(String code);

    /** Inserts a new course and returns it with its generated id. */
    Course save(Course course);

    /** minCredits == null means "no filter". */
    PageResult<Course> findAll(Integer minCredits, PageQuery query);

    /**
     * Takes one seat if, and only if, one is free. Atomic inside the database, so two concurrent
     * requests can never take the last seat together. Returns false when the course is full.
     */
    boolean reserveSeat(long courseId);

    /** Gives one seat back; the counter never goes below 0. */
    void releaseSeat(long courseId);
}
