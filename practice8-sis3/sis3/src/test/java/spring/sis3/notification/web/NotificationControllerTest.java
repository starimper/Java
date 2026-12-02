package spring.sis3.notification.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import spring.sis3.notification.app.NotificationService;
import spring.sis3.notification.domain.Notification;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)

@AutoConfigureMockMvc(addFilters = false)
@Import(NotificationApiMapper.class)
class NotificationControllerTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    NotificationService notificationService;

    @Test
    void listsTheNotificationsOfAStudent() throws Exception {
        when(notificationService.listForStudent(77)).thenReturn(List.of(
                new Notification(5L, 77, 1, "You are enrolled in course 1 (enrollment 12)",
                        Instant.parse("2026-11-17T10:00:00Z"))));

        mvc.perform(get("/api/v1/students/77/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(5))
                .andExpect(jsonPath("$[0].studentId").value(77))
                .andExpect(jsonPath("$[0].message").value("You are enrolled in course 1 (enrollment 12)"));
    }

    @Test
    void noNotificationsIsAnEmptyArrayNotA404() throws Exception {
        when(notificationService.listForStudent(78)).thenReturn(List.of());

        mvc.perform(get("/api/v1/students/78/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void aNonPositiveStudentIdIsA400() throws Exception {
        mvc.perform(get("/api/v1/students/0/notifications"))
                .andExpect(status().isBadRequest());
    }
}
