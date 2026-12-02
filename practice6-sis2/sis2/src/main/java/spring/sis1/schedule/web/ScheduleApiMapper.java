package spring.sis1.schedule.web;

import org.springframework.stereotype.Component;
import spring.sis1.schedule.domain.CourseSchedule;
import spring.sis1.schedule.web.dto.ScheduleResponse;

/** Domain -> DTO for the schedule endpoint. */
@Component
public class ScheduleApiMapper {

    public ScheduleResponse toResponse(CourseSchedule schedule) {
        return new ScheduleResponse(schedule.courseCode(), schedule.available(),
                schedule.sessions().stream()
                        .map(s -> new ScheduleResponse.SessionResponse(s.day(), s.start(), s.end(), s.room()))
                        .toList());
    }
}
