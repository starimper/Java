package spring.practice4_2.web.dto;

import jakarta.validation.constraints.NotNull;
import spring.practice4_2.domain.EnrollmentStatus;

public record UpdateEnrollmentStatusRequest(@NotNull EnrollmentStatus status) {
}
