package spring.practice4.web.dto;

import spring.practice4.domain.Enrollment;
import spring.practice4.domain.EnrollmentStatus;

import java.time.LocalDateTime;

public record EnrollmentResponse(
        long id, long studentId, long courseId, LocalDateTime enrolledAt, EnrollmentStatus status) {

    public static EnrollmentResponse from(Enrollment enrollment) {
        return new EnrollmentResponse(enrollment.getId(), enrollment.getStudentId(), enrollment.getCourse().getId(),
                enrollment.getEnrolledAt(), enrollment.getStatus());
    }
}
