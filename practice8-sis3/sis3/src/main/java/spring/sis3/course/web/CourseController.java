package spring.sis3.course.web;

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
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import spring.sis3.course.app.CourseService;
import spring.sis3.course.domain.Course;
import spring.sis3.course.web.dto.CourseResponse;
import spring.sis3.course.web.dto.CreateCourseRequest;
import spring.sis3.enrollment.app.EnrollmentService;
import spring.sis3.enrollment.web.EnrollmentApiMapper;
import spring.sis3.enrollment.web.dto.EnrollmentResponse;

import java.net.URI;
import java.util.List;

@Tag(name = "Courses", description = "Course catalogue and the active enrollments of a course")
@RestController
@RequestMapping("/api/v1/courses")
public class CourseController {

    private final CourseService courses;
    private final EnrollmentService enrollments;
    private final CourseApiMapper courseMapper;
    private final EnrollmentApiMapper enrollmentMapper;

    public CourseController(CourseService courses, EnrollmentService enrollments,
                            CourseApiMapper courseMapper, EnrollmentApiMapper enrollmentMapper) {
        this.courses = courses;
        this.enrollments = enrollments;
        this.courseMapper = courseMapper;
        this.enrollmentMapper = enrollmentMapper;
    }

    @Operation(summary = "List courses, paged",
            description = "Optional filter by minimum credits. Sortable by id, code, title, credits, capacity, enrolledCount. "
                    + "The page size is capped at 100.")
    @ApiResponse(responseCode = "200", description = "A page of courses")
    @ApiResponse(responseCode = "400", description = "Unknown sort property or invalid paging",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping
    public PagedModel<CourseResponse> list(@RequestParam(required = false) Integer minCredits,
                                            @ParameterObject @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return courseMapper.toPagedModel(
                courses.list(minCredits, courseMapper.toPageQuery(pageable)), pageable);
    }

    @Operation(summary = "Get one course",
            description = "Served from a cache; the cache entry is evicted whenever an enrollment changes the seat count.")
    @ApiResponse(responseCode = "200", description = "Found")
    @ApiResponse(responseCode = "400", description = "Id is not a positive number",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such course",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}")
    public CourseResponse get(@Parameter(example = "1") @PathVariable @Positive long id) {
        return courseMapper.toResponse(courses.findById(id));
    }

    @SecurityRequirement(name = OpenApiConfig.BEARER)
    @Operation(summary = "List the active enrollments of a course")
    @ApiResponse(responseCode = "200", description = "Active (not cancelled) enrollments, possibly empty")
    @ApiResponse(responseCode = "400", description = "Id is not a positive number",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such course",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No token, or the token is invalid or expired",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}/enrollments")
    public List<EnrollmentResponse> listEnrollments(@Parameter(example = "1") @PathVariable @Positive long id) {
        return enrollments.listActiveByCourse(id).stream()
                .map(enrollmentMapper::toResponse)
                .toList();
    }

    @SecurityRequirement(name = OpenApiConfig.BEARER)
    @Operation(summary = "Create a course",
            description = "ADMIN only.")
    @ApiResponse(responseCode = "201", description = "Created; the Location header points to the new course")
    @ApiResponse(responseCode = "400", description = "Validation failed; the 'errors' array lists every invalid field",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "A course with this code already exists",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No token, or the token is invalid or expired",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "The token is valid but the role is not allowed",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    public ResponseEntity<CourseResponse> create(@Valid @RequestBody CreateCourseRequest request,
                                                  UriComponentsBuilder uri) {
        Course created = courses.create(courseMapper.toCommand(request));
        URI location = uri.path("/api/v1/courses/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(courseMapper.toResponse(created));
    }
}
