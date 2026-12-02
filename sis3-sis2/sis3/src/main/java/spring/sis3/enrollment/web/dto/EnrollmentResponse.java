package spring.sis3.enrollment.web.dto;

import spring.sis3.enrollment.domain.EnrollmentStatus;

import java.time.LocalDateTime;

public record EnrollmentResponse(
        long id, long studentId, long courseId, LocalDateTime enrolledAt, EnrollmentStatus status) {
}
