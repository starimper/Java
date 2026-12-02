package spring.sis1.course.web;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Component;
import spring.sis1.course.app.CreateCourseCommand;
import spring.sis1.course.domain.Course;
import spring.sis1.course.web.dto.CourseResponse;
import spring.sis1.course.web.dto.CreateCourseRequest;
import spring.sis1.shared.paging.PageQuery;
import spring.sis1.shared.paging.PageResult;

/** DTO <-> domain, at the edge of the application. Only the web layer uses it. */
@Component
public class CourseApiMapper {

    public CreateCourseCommand toCommand(CreateCourseRequest request) {
        return new CreateCourseCommand(request.code(), request.title(), request.credits(), request.capacity());
    }

    public CourseResponse toResponse(Course course) {
        return new CourseResponse(course.getId(), course.getCode(), course.getTitle(),
                course.getCredits(), course.getCapacity(), course.getEnrolledCount());
    }

    /** Spring's Pageable stops here: below the web layer the framework-free PageQuery is used. */
    public PageQuery toPageQuery(Pageable pageable) {
        return new PageQuery(pageable.getPageNumber(), pageable.getPageSize(),
                pageable.getSort().stream()
                        .map(order -> new PageQuery.Order(order.getProperty(), order.isAscending()))
                        .toList());
    }

    public PagedModel<CourseResponse> toPagedModel(PageResult<Course> result, Pageable pageable) {
        PageResult<CourseResponse> mapped = result.map(this::toResponse);
        return new PagedModel<>(new PageImpl<>(mapped.content(), pageable, mapped.totalElements()));
    }
}
