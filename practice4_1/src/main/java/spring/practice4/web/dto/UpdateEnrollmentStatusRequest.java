package spring.practice4.web.dto;

import jakarta.validation.constraints.NotNull;
import spring.practice4.domain.EnrollmentStatus;

public record UpdateEnrollmentStatusRequest(@NotNull EnrollmentStatus status) {
}
