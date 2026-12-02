package spring.sis3.enrollment.web.dto;

import jakarta.validation.constraints.NotNull;
import spring.sis3.enrollment.domain.EnrollmentStatus;

// The status values (ENROLLED, CANCELLED) are the API contract, so the enum is shared with the domain.
public record UpdateEnrollmentStatusRequest(@NotNull EnrollmentStatus status) {
}
