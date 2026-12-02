package spring.sis3.course.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateCourseRequest(
        @Schema(example = "INFT3132") @NotBlank @Pattern(regexp = "^[A-Z]{2,6}[0-9]{3,4}$", message = "must look like INFT3132") String code,
        @Schema(example = "Backend Framework. Spring") @NotBlank @Size(max = 150) String title,
        @Schema(example = "5") @Min(1) @Max(6) int credits,
        @Schema(example = "25") @Positive int capacity) {
}
