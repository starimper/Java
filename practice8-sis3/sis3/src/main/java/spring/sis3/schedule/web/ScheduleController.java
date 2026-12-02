package spring.sis3.schedule.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import spring.sis3.schedule.app.ScheduleService;
import spring.sis3.schedule.web.dto.ScheduleResponse;

@Tag(name = "Schedule", description = "Course timetable fetched from an external schedule service")
@RestController
@RequestMapping("/api/v1/courses/{id}/schedule")
public class ScheduleController {

    private final ScheduleService schedules;
    private final ScheduleApiMapper mapper;

    public ScheduleController(ScheduleService schedules, ScheduleApiMapper mapper) {
        this.schedules = schedules;
        this.mapper = mapper;
    }

    @Operation(summary = "Get the weekly schedule of a course",
            description = "Calls an external service with a connect and a read timeout. If that service is down, "
                    + "too slow or answers with an error, the response is still 200 but has available=false "
                    + "and no sessions (degraded fallback).")
    @ApiResponse(responseCode = "200", description = "The schedule, or the degraded fallback (available=false)")
    @ApiResponse(responseCode = "400", description = "Id is not a positive number",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No such course",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping
    public ScheduleResponse get(@Parameter(example = "1") @PathVariable @Positive long id) {
        return mapper.toResponse(schedules.forCourse(id));
    }
}
