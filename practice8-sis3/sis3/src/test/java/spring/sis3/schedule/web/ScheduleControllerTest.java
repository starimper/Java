package spring.sis3.schedule.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import spring.sis3.schedule.app.ScheduleService;
import spring.sis3.schedule.domain.CourseSchedule;
import spring.sis3.shared.NotFoundException;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ScheduleController.class)

@AutoConfigureMockMvc(addFilters = false)
@Import(ScheduleApiMapper.class)
class ScheduleControllerTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    ScheduleService scheduleService;

    @Test
    void returnsTheScheduleAsJson() throws Exception {
        when(scheduleService.forCourse(1)).thenReturn(CourseSchedule.of("INFT3132",
                List.of(new CourseSchedule.Session("MONDAY", "10:00", "11:50", "435"))));

        mvc.perform(get("/api/v1/courses/1/schedule"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseCode").value("INFT3132"))
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.sessions[0].day").value("MONDAY"))
                .andExpect(jsonPath("$.sessions[0].room").value("435"));
    }

    @Test
    void theDegradedFallbackIsStillA200ButFlaggedAsNotAvailable() throws Exception {
        when(scheduleService.forCourse(1)).thenReturn(CourseSchedule.unavailable("INFT3132"));

        mvc.perform(get("/api/v1/courses/1/schedule"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.sessions").isEmpty());
    }

    @Test
    void anUnknownCourseIsA404ProblemDetail() throws Exception {
        when(scheduleService.forCourse(999)).thenThrow(new NotFoundException("Course 999 not found"));

        mvc.perform(get("/api/v1/courses/999/schedule"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.title").value("Not found"));
    }

    @Test
    void aNonPositiveIdIsA400() throws Exception {
        mvc.perform(get("/api/v1/courses/0/schedule"))
                .andExpect(status().isBadRequest());
    }
}
