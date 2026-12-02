package spring.sis3.security.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @Schema(example = "student") @NotBlank @Size(max = 64) String username,
        @Schema(example = "student123") @NotBlank @Size(max = 72) String password) {
}
