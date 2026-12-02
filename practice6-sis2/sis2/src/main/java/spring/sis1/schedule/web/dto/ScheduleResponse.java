package spring.sis1.schedule.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/** What the API returns for GET /courses/{id}/schedule. */
public record ScheduleResponse(
        @Schema(example = "INFT3132") String courseCode,
        @Schema(description = "false = the schedule service could not be reached; the sessions list is then empty "
                + "and does not mean the course has no classes") boolean available,
        List<SessionResponse> sessions) {

    public record SessionResponse(
            @Schema(example = "MONDAY") String day,
            @Schema(example = "10:00") String start,
            @Schema(example = "11:50") String end,
            @Schema(example = "435") String room) {
    }
}
