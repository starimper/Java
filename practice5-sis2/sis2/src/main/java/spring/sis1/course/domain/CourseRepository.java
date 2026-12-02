package spring.sis1.course.domain;

import spring.sis1.shared.paging.PageQuery;
import spring.sis1.shared.paging.PageResult;

import java.util.Optional;


public interface CourseRepository {

    Optional<Course> findById(long id);

    boolean existsById(long id);

    boolean existsByCode(String code);

    Course save(Course course);

    PageResult<Course> findAll(Integer minCredits, PageQuery query);

    boolean reserveSeat(long courseId);

    void releaseSeat(long courseId);
}
