package spring.sis3.course.web;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import spring.sis3.course.app.CourseService;
import spring.sis3.course.app.CreateCourseCommand;
import spring.sis3.course.domain.Course;
import spring.sis3.course.domain.CourseConflictException;
import spring.sis3.enrollment.app.EnrollmentService;
import spring.sis3.enrollment.domain.Enrollment;
import spring.sis3.enrollment.domain.EnrollmentStatus;
import spring.sis3.enrollment.web.EnrollmentApiMapper;
import spring.sis3.shared.InvalidRequestException;
import spring.sis3.shared.NotFoundException;
import spring.sis3.shared.paging.PageQuery;
import spring.sis3.shared.paging.PageResult;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.endsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web-layer slice test: only the controller, the mappers and the exception handler are loaded
 * (the handler is picked up automatically because it is a @RestControllerAdvice). The services
 * are mocks, so no database and no business logic is involved.
 */
@WebMvcTest(CourseController.class)
@Import({CourseApiMapper.class, EnrollmentApiMapper.class})
class CourseControllerTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    CourseService courseService;

    @MockBean
    EnrollmentService enrollmentService;

    private static Course course(long id) {
        return Course.restore(id, "INFT3132", "Backend Framework. Spring", 5, 25, 2);
    }

    // ------------------------------------------------------------------ GET one

    @Test
    void getReturnsTheCourseAsJson() throws Exception {
        when(courseService.findById(1)).thenReturn(course(1));

        mvc.perform(get("/api/v1/courses/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.code").value("INFT3132"))
                .andExpect(jsonPath("$.capacity").value(25))
                .andExpect(jsonPath("$.enrolledCount").value(2));
    }

    @Test
    void unknownCourseIs404WithAProblemBody() throws Exception {
        when(courseService.findById(9999)).thenThrow(new NotFoundException("Course 9999 not found"));

        mvc.perform(get("/api/v1/courses/9999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Not found"))
                .andExpect(jsonPath("$.detail").value("Course 9999 not found"));
    }

    @Test
    void nonPositiveIdIs400() throws Exception {
        mvc.perform(get("/api/v1/courses/-5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void nonNumericIdIs400() throws Exception {
        mvc.perform(get("/api/v1/courses/abc"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ list

    @Test
    void listReturnsAPagedModelAndDefaultsToSortById() throws Exception {
        when(courseService.list(isNull(), any(PageQuery.class)))
                .thenReturn(new PageResult<>(List.of(course(1)), 1));

        mvc.perform(get("/api/v1/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].code").value("INFT3132"))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.page.size").value(20));

        ArgumentCaptor<PageQuery> query = ArgumentCaptor.forClass(PageQuery.class);
        verify(courseService).list(isNull(), query.capture());
        assertEquals(List.of(new PageQuery.Order("id", true)), query.getValue().orders());
    }

    @Test
    void listPassesFilterPageAndSortToTheService() throws Exception {
        when(courseService.list(eq(4), any(PageQuery.class))).thenReturn(new PageResult<>(List.of(), 0));

        mvc.perform(get("/api/v1/courses?minCredits=4&page=1&size=3&sort=credits,desc"))
                .andExpect(status().isOk());

        ArgumentCaptor<PageQuery> query = ArgumentCaptor.forClass(PageQuery.class);
        verify(courseService).list(eq(4), query.capture());
        assertEquals(1, query.getValue().page());
        assertEquals(3, query.getValue().size());
        assertEquals(List.of(new PageQuery.Order("credits", false)), query.getValue().orders());
    }

    @Test
    void pageSizeIsCappedAt100() throws Exception {
        when(courseService.list(isNull(), any(PageQuery.class))).thenReturn(new PageResult<>(List.of(), 0));

        mvc.perform(get("/api/v1/courses?size=1000")).andExpect(status().isOk());

        ArgumentCaptor<PageQuery> query = ArgumentCaptor.forClass(PageQuery.class);
        verify(courseService).list(isNull(), query.capture());
        assertEquals(100, query.getValue().size());
    }

    @Test
    void anUnsupportedSortPropertyIs400() throws Exception {
        when(courseService.list(isNull(), any(PageQuery.class)))
                .thenThrow(new InvalidRequestException("Cannot sort by 'password'"));

        mvc.perform(get("/api/v1/courses?sort=password"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));
    }

    @Test
    void activeEnrollmentsOfACourseAreListed() throws Exception {
        Enrollment e = Enrollment.restore(1, 1001, 1, LocalDateTime.of(2026, 9, 1, 9, 0), EnrollmentStatus.ENROLLED, 0);
        when(enrollmentService.listActiveByCourse(1)).thenReturn(List.of(e));

        mvc.perform(get("/api/v1/courses/1/enrollments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].studentId").value(1001))
                .andExpect(jsonPath("$[0].status").value("ENROLLED"));
    }

    // ------------------------------------------------------------------ create

    @Test
    void createReturns201WithALocationHeaderAndPassesACommandToTheService() throws Exception {
        when(courseService.create(any(CreateCourseCommand.class)))
                .thenReturn(Course.restore(9, "INFT4999", "Capstone Project", 6, 20, 0));

        mvc.perform(post("/api/v1/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"INFT4999","title":"Capstone Project","credits":6,"capacity":20}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/v1/courses/9")))
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.code").value("INFT4999"));

        ArgumentCaptor<CreateCourseCommand> command = ArgumentCaptor.forClass(CreateCourseCommand.class);
        verify(courseService).create(command.capture());
        assertEquals(new CreateCourseCommand("INFT4999", "Capstone Project", 6, 20), command.getValue());
    }

    @Test
    void createWithAnEmptyBodyIs400AndListsEveryInvalidField() throws Exception {
        mvc.perform(post("/api/v1/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(4));   // code, title, credits, capacity
    }

    @Test
    void createWithAMalformedCodeIs400() throws Exception {
        mvc.perform(post("/api/v1/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"inft","title":"Capstone Project","credits":6,"capacity":20}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("code"));
    }

    @Test
    void createWithADuplicateCodeIs409() throws Exception {
        when(courseService.create(any(CreateCourseCommand.class)))
                .thenThrow(new CourseConflictException("Course code INFT3132 already exists"));

        mvc.perform(post("/api/v1/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"INFT3132","title":"Same code again","credits":5,"capacity":10}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("DUPLICATE_CODE"));
    }
}
