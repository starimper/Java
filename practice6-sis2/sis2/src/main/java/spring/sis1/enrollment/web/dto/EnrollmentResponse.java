package spring.sis1.enrollment.web.dto;

import spring.sis1.enrollment.domain.EnrollmentStatus;

import java.time.LocalDateTime;

public record EnrollmentResponse(
        long id, long studentId, long courseId, LocalDateTime enrolledAt, EnrollmentStatus status) {
}
