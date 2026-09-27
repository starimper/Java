package spring.sis1.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateEnrollmentRequest(
        @NotNull @Positive Long studentId,
        @NotNull @Positive Long courseId) {
}
