package spring.sis3.notification.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

public record NotificationResponse(
        @Schema(example = "1") long id,
        @Schema(example = "77") long studentId,
        @Schema(example = "1") long courseId,
        @Schema(example = "You are enrolled in course 1 (enrollment 12)") String message,
        Instant createdAt) {
}
