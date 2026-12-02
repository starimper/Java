package spring.sis3.course.domain;

import spring.sis3.shared.paging.PageQuery;
import spring.sis3.shared.paging.PageResult;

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
