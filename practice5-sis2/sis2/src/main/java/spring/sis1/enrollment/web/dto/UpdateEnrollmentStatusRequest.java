package spring.sis1.enrollment.web.dto;

import jakarta.validation.constraints.NotNull;
import spring.sis1.enrollment.domain.EnrollmentStatus;

public record UpdateEnrollmentStatusRequest(@NotNull EnrollmentStatus status) {
}
