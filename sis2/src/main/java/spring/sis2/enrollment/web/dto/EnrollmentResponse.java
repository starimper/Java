package spring.sis2.enrollment.web.dto;

import spring.sis2.enrollment.domain.EnrollmentStatus;

import java.time.LocalDateTime;

public record EnrollmentResponse(
        long id, long studentId, long courseId, LocalDateTime enrolledAt, EnrollmentStatus status) {
}
