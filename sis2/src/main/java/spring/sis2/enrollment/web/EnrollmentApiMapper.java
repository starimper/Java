package spring.sis2.enrollment.web;

import org.springframework.stereotype.Component;
import spring.sis2.enrollment.app.EnrollStudentCommand;
import spring.sis2.enrollment.domain.Enrollment;
import spring.sis2.enrollment.web.dto.CreateEnrollmentRequest;
import spring.sis2.enrollment.web.dto.EnrollmentResponse;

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
