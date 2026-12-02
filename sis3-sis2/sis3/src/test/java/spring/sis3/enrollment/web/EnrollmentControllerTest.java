package spring.sis3.enrollment.web;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import spring.sis3.enrollment.app.EnrollStudentCommand;
import spring.sis3.enrollment.app.EnrollmentService;
import spring.sis3.enrollment.domain.Enrollment;
import spring.sis3.enrollment.domain.EnrollmentConflictException;
import spring.sis3.enrollment.domain.EnrollmentStatus;
import spring.sis3.shared.NotFoundException;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.endsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web-layer slice test for the enrollment endpoints. The service is a mock. */
@WebMvcTest(EnrollmentController.class)
@Import(EnrollmentApiMapper.class)
class EnrollmentControllerTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    EnrollmentService enrollmentService;

    private static Enrollment enrollment(long id, EnrollmentStatus status) {
        return Enrollment.restore(id, 1001, 1, LocalDateTime.of(2026, 9, 1, 9, 0), status, 0);
    }

    // ------------------------------------------------------------------ GET

    @Test
    void getReturnsTheEnrollmentWithoutLeakingInternals() throws Exception {
        when(enrollmentService.findById(5)).thenReturn(enrollment(5, EnrollmentStatus.ENROLLED));

        mvc.perform(get("/api/v1/enrollments/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.studentId").value(1001))
                .andExpect(jsonPath("$.courseId").value(1))
                .andExpect(jsonPath("$.status").value("ENROLLED"))
                .andExpect(jsonPath("$.version").doesNotExist());   // the version is a persistence detail
    }

    @Test
    void unknownEnrollmentIs404() throws Exception {
        when(enrollmentService.findById(9999)).thenThrow(new NotFoundException("Enrollment 9999 not found"));

        mvc.perform(get("/api/v1/enrollments/9999"))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ POST

    @Test
    void createReturns201AndPassesACommandToTheService() throws Exception {
        when(enrollmentService.enroll(any(EnrollStudentCommand.class)))
                .thenReturn(enrollment(10, EnrollmentStatus.ENROLLED));

        mvc.perform(post("/api/v1/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentId":2001,"courseId":1}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/v1/enrollments/10")))
                .andExpect(jsonPath("$.id").value(10));

        ArgumentCaptor<EnrollStudentCommand> command = ArgumentCaptor.forClass(EnrollStudentCommand.class);
        verify(enrollmentService).enroll(command.capture());
        assertEquals(new EnrollStudentCommand(2001, 1), command.getValue());
    }

    @Test
    void createWithAnEmptyBodyIs400() throws Exception {
        mvc.perform(post("/api/v1/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(2));   // studentId, courseId
    }

    @Test
    void createWithAnUnknownJsonFieldIs400() throws Exception {
        mvc.perform(post("/api/v1/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentId":2002,"courseId":1,"status":"CANCELLED"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createForACourseThatDoesNotExistIs404() throws Exception {
        when(enrollmentService.enroll(any(EnrollStudentCommand.class)))
                .thenThrow(new NotFoundException("Course 9999 not found"));

        mvc.perform(post("/api/v1/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentId":2001,"courseId":9999}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void duplicateEnrollmentIs409WithTheConflictingId() throws Exception {
        when(enrollmentService.enroll(any(EnrollStudentCommand.class)))
                .thenThrow(new EnrollmentConflictException("already enrolled", "ALREADY_ENROLLED", 2L));

        mvc.perform(post("/api/v1/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentId":1002,"courseId":1}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("ALREADY_ENROLLED"))
                .andExpect(jsonPath("$.conflictingEnrollmentId").value(2));
    }

    @Test
    void fullCourseIs409() throws Exception {
        when(enrollmentService.enroll(any(EnrollStudentCommand.class)))
                .thenThrow(new EnrollmentConflictException("no free seats", "COURSE_FULL", null));

        mvc.perform(post("/api/v1/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentId":3001,"courseId":7}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("COURSE_FULL"))
                .andExpect(jsonPath("$.conflictingEnrollmentId").doesNotExist());
    }

    // ------------------------------------------------------------------ PATCH

    @Test
    void patchChangesTheStatus() throws Exception {
        when(enrollmentService.updateStatus(5, EnrollmentStatus.ENROLLED))
                .thenReturn(enrollment(5, EnrollmentStatus.ENROLLED));

        mvc.perform(patch("/api/v1/enrollments/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"ENROLLED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENROLLED"));
    }

    // PATCH has @Positive on the id AND @Valid on the body, so a bad body arrives as a
    // HandlerMethodValidationException. The handler must still produce the same error shape.
    @Test
    void patchWithAnEmptyBodyIs400WithTheSameErrorShape() throws Exception {
        mvc.perform(patch("/api/v1/enrollments/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"))
                .andExpect(jsonPath("$.errors[0].field").value("status"));
    }

    @Test
    void patchWithAnUnknownStatusIs400() throws Exception {
        mvc.perform(patch("/api/v1/enrollments/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"PENDING"}
                                """))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ DELETE

    @Test
    void deleteCancelsAndReturns204() throws Exception {
        mvc.perform(delete("/api/v1/enrollments/5"))
                .andExpect(status().isNoContent());

        verify(enrollmentService).cancel(5);
    }

    @Test
    void deletingAnAlreadyCancelledEnrollmentIs409() throws Exception {
        doThrow(new EnrollmentConflictException("already cancelled", "ALREADY_CANCELLED", null))
                .when(enrollmentService).cancel(3);

        mvc.perform(delete("/api/v1/enrollments/3"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("ALREADY_CANCELLED"));
    }

    // ------------------------------------------------------------------ database-level conflicts

    @Test
    void aLostRaceOnTheUniqueIndexIs409NotAnInternalError() throws Exception {
        when(enrollmentService.enroll(any(EnrollStudentCommand.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint"));

        mvc.perform(post("/api/v1/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"studentId":1002,"courseId":1}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("DATA_INTEGRITY"));
    }

    @Test
    void aStaleUpdateIs409WithConcurrentUpdate() throws Exception {
        when(enrollmentService.updateStatus(5, EnrollmentStatus.CANCELLED))
                .thenThrow(new ObjectOptimisticLockingFailureException(Enrollment.class, 5L));

        mvc.perform(patch("/api/v1/enrollments/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"CANCELLED"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("CONCURRENT_UPDATE"));
    }

    @Test
    void anUnexpectedErrorIs500AndDoesNotLeakItsMessage() throws Exception {
        when(enrollmentService.findById(5)).thenThrow(new IllegalStateException("secret internal detail"));

        mvc.perform(get("/api/v1/enrollments/5"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred"));
    }
}
