package spring.sis1.enrollment.web;

import org.springframework.stereotype.Component;
import spring.sis1.enrollment.app.EnrollStudentCommand;
import spring.sis1.enrollment.domain.Enrollment;
import spring.sis1.enrollment.web.dto.CreateEnrollmentRequest;
import spring.sis1.enrollment.web.dto.EnrollmentResponse;

/** DTO <-> domain, at the edge of the application. */
@Component
public class EnrollmentApiMapper {

    public EnrollStudentCommand toCommand(CreateEnrollmentRequest request) {
        return new EnrollStudentCommand(request.studentId(), request.courseId());
    }

    public EnrollmentResponse toResponse(Enrollment enrollment) {
        return new EnrollmentResponse(enrollment.getId(), enrollment.getStudentId(), enrollment.getCourseId(),
                enrollment.getEnrolledAt(), enrollment.getStatus());
    }
}
