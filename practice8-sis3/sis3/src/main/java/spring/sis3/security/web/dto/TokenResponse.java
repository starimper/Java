package spring.sis3.security.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record TokenResponse(
        @Schema(description = "Signed JWT; send it as 'Authorization: Bearer <accessToken>'") String accessToken,
        @Schema(example = "Bearer") String tokenType,
        @Schema(description = "Seconds until the token expires", example = "900") long expiresIn) {
}
