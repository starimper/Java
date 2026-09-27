package spring.sis1.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateCourseRequest(
        @NotBlank @Pattern(regexp = "^[A-Z]{2,6}[0-9]{3,4}$", message = "must look like INFT3132") String code,
        @NotBlank @Size(max = 150) String title,
        @Min(1) @Max(6) int credits,
        @Positive int capacity) {
}

