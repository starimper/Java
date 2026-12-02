package spring.sis1.course.infra;

import org.springframework.stereotype.Component;
import spring.sis1.course.domain.Course;

/** Domain <-> persistence. Hand-written because Course has no setters and is rebuilt via restore(). */
@Component
public class CourseEntityMapper {

    public CourseEntity toEntity(Course course) {
        return new CourseEntity(course.getId(), course.getCode(), course.getTitle(),
                course.getCredits(), course.getCapacity(), course.getEnrolledCount());
    }

    public Course toDomain(CourseEntity entity) {
        return Course.restore(entity.getId(), entity.getCode(), entity.getTitle(),
                entity.getCredits(), entity.getCapacity(), entity.getEnrolledCount());
    }
}
