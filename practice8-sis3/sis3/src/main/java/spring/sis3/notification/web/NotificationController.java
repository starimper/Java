package spring.sis3.notification.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import spring.sis3.shared.config.OpenApiConfig;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import spring.sis3.notification.app.NotificationService;
import spring.sis3.notification.web.dto.NotificationResponse;

import java.util.List;

@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Notifications", description = "Notifications created by the Kafka consumer of StudentEnrolled events")
@RestController
@RequestMapping("/api/v1/students/{studentId}/notifications")
public class NotificationController {

    private final NotificationService notifications;
    private final NotificationApiMapper mapper;

    public NotificationController(NotificationService notifications, NotificationApiMapper mapper) {
        this.notifications = notifications;
        this.mapper = mapper;
    }

    @Operation(summary = "List the notifications of a student, newest first",
            description = "Notifications are created asynchronously: enrolling a student publishes an event to Kafka "
                    + "and a consumer stores the notification a moment later.")
    @ApiResponse(responseCode = "200", description = "The notifications, possibly empty")
    @ApiResponse(responseCode = "400", description = "Student id is not a positive number",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No token, or the token is invalid or expired",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping
    public List<NotificationResponse> list(@Parameter(example = "77") @PathVariable @Positive long studentId) {
        return notifications.listForStudent(studentId).stream().map(mapper::toResponse).toList();
    }
}
