package spring.sis1.web.dto;

import jakarta.validation.constraints.NotNull;
import spring.sis1.domain.EnrollmentStatus;

public record UpdateEnrollmentStatusRequest(@NotNull EnrollmentStatus status) {
}

