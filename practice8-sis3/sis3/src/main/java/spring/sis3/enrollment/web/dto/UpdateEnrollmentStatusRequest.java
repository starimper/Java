package spring.sis3.enrollment.web.dto;

import jakarta.validation.constraints.NotNull;
import spring.sis3.enrollment.domain.EnrollmentStatus;

public record UpdateEnrollmentStatusRequest(@NotNull EnrollmentStatus status) {
}
