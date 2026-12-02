package spring.sis2.enrollment.web.dto;

import jakarta.validation.constraints.NotNull;
import spring.sis2.enrollment.domain.EnrollmentStatus;

public record UpdateEnrollmentStatusRequest(@NotNull EnrollmentStatus status) {
}
