package spring.sis3.enrollment.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateEnrollmentRequest(
        @Schema(example = "77") @NotNull @Positive Long studentId,
        @Schema(example = "1") @NotNull @Positive Long courseId) {
}
