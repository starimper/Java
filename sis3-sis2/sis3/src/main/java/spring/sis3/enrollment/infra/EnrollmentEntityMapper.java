package spring.sis3.enrollment.infra;

import org.springframework.stereotype.Component;
import spring.sis3.enrollment.domain.Enrollment;

@Component
public class EnrollmentEntityMapper {

    public EnrollmentEntity toEntity(Enrollment enrollment) {
        return new EnrollmentEntity(enrollment.getId(), enrollment.getStudentId(), enrollment.getCourseId(),
                enrollment.getEnrolledAt(), enrollment.getStatus(), enrollment.getVersion());
    }

    public Enrollment toDomain(EnrollmentEntity entity) {
        return Enrollment.restore(entity.getId(), entity.getStudentId(), entity.getCourseId(),
                entity.getEnrolledAt(), entity.getStatus(), entity.getVersion());
    }
}
