package spring.sis3.enrollment.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import spring.sis3.shared.config.OpenApiConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import spring.sis3.enrollment.app.EnrollmentService;
import spring.sis3.enrollment.domain.Enrollment;
import spring.sis3.enrollment.web.dto.CreateEnrollmentRequest;
import spring.sis3.enrollment.web.dto.EnrollmentResponse;
import spring.sis3.enrollment.web.dto.UpdateEnrollmentStatusRequest;

import java.net.URI;

@SecurityRequirement(name = OpenApiConfig.BEARER)
@Tag(name = "Enrollments", description = "Enroll a student in a course, change the status, cancel")
@RestController
@RequestMapping("/api/v1/enrollments")
public class EnrollmentController {

    private final EnrollmentService enrollments;
    private final EnrollmentApiMapper mapper;

    public EnrollmentController(EnrollmentService enrollments, EnrollmentApiMapper mapper) {
        this.enrollments = enrollments;
        this.mapper = mapper;
    }

    @Operation(summary = "Get one enrollment")
    @ApiResponse(responseCode = "200", description = "Found")
    @ApiResponse(responseCode = "400", description = "Id is not a positive number",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such enrollment",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No token, or the token is invalid or expired",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}")
    public EnrollmentResponse get(@Parameter(example = "1") @PathVariable @Positive long id) {
        return mapper.toResponse(enrollments.findById(id));
    }

    @Operation(summary = "Enroll a student in a course",
            description = "Takes one seat atomically. A student can have only one active enrollment per course.")
    @ApiResponse(responseCode = "201", description = "Enrolled; the Location header points to the enrollment")
    @ApiResponse(responseCode = "400", description = "Validation failed",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such course",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "COURSE_FULL or ALREADY_ENROLLED (see the 'reason' field)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No token, or the token is invalid or expired",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "The token is valid but the role is not allowed",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    public ResponseEntity<EnrollmentResponse> create(@Valid @RequestBody CreateEnrollmentRequest request,
                                                       UriComponentsBuilder uri) {
        Enrollment created = enrollments.enroll(mapper.toCommand(request));
        URI location = uri.path("/api/v1/enrollments/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(mapper.toResponse(created));
    }

    @Operation(summary = "Change the status of an enrollment",
            description = "CANCELLED releases the seat; ENROLLED takes a seat again if one is free.")
    @ApiResponse(responseCode = "200", description = "Updated (also returned unchanged if the status was already the requested one)")
    @ApiResponse(responseCode = "400", description = "Validation failed",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such enrollment",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "COURSE_FULL, ALREADY_ENROLLED or CONCURRENT_UPDATE",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No token, or the token is invalid or expired",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PatchMapping("/{id}")
    public EnrollmentResponse updateStatus(@Parameter(example = "1") @PathVariable @Positive long id,
                                            @Valid @RequestBody UpdateEnrollmentStatusRequest request) {
        return mapper.toResponse(enrollments.updateStatus(id, request.status()));
    }

    @Operation(summary = "Cancel an enrollment",
            description = "The row is kept as history with status CANCELLED and the seat is released.")
    @ApiResponse(responseCode = "204", description = "Cancelled")
    @ApiResponse(responseCode = "400", description = "Id is not a positive number",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such enrollment",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "ALREADY_CANCELLED",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No token, or the token is invalid or expired",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@Parameter(example = "1") @PathVariable @Positive long id) {
        enrollments.cancel(id);
        return ResponseEntity.noContent().build();
    }
}
