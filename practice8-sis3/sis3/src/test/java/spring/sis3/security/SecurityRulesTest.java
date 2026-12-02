package spring.sis3.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import spring.sis3.course.app.CourseService;
import spring.sis3.course.domain.Course;
import spring.sis3.course.web.CourseApiMapper;
import spring.sis3.course.web.CourseController;
import spring.sis3.enrollment.app.EnrollmentService;
import spring.sis3.enrollment.domain.Enrollment;
import spring.sis3.enrollment.domain.EnrollmentStatus;
import spring.sis3.enrollment.web.EnrollmentApiMapper;
import spring.sis3.enrollment.web.EnrollmentController;
import spring.sis3.notification.app.NotificationService;
import spring.sis3.notification.web.NotificationApiMapper;
import spring.sis3.notification.web.NotificationController;
import spring.sis3.schedule.app.ScheduleService;
import spring.sis3.schedule.domain.CourseSchedule;
import spring.sis3.schedule.web.ScheduleApiMapper;
import spring.sis3.schedule.web.ScheduleController;
import spring.sis3.security.app.AuthService;
import spring.sis3.security.app.IssuedToken;
import spring.sis3.security.app.TokenService;
import spring.sis3.security.config.JwtConfig;
import spring.sis3.security.config.ProblemDetailSecurityHandlers;
import spring.sis3.security.config.SecurityConfig;
import spring.sis3.security.web.AuthController;
import spring.sis3.shared.config.ClockConfig;
import spring.sis3.shared.paging.PageQuery;
import spring.sis3.shared.paging.PageResult;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {CourseController.class, EnrollmentController.class, NotificationController.class,
        ScheduleController.class, AuthController.class})
@Import({SecurityConfig.class, JwtConfig.class, ProblemDetailSecurityHandlers.class, TokenService.class,
        ClockConfig.class, CourseApiMapper.class, EnrollmentApiMapper.class, NotificationApiMapper.class,
        ScheduleApiMapper.class})
@TestPropertySource(properties = "jwt.allow-ephemeral-key=true")
class SecurityRulesTest {

    private static final String NEW_COURSE = """
            {"code":"INFT4999","title":"Capstone Project","credits":6,"capacity":20}
            """;
    private static final String NEW_ENROLLMENT = """
            {"studentId":2001,"courseId":1}
            """;

    @Autowired
    MockMvc mvc;
    @Autowired
    TokenService tokens;
    @Autowired
    JwtEncoder encoder;

    @MockBean
    CourseService courses;
    @MockBean
    EnrollmentService enrollments;
    @MockBean
    NotificationService notifications;
    @MockBean
    ScheduleService schedules;
    @MockBean
    AuthService auth;
    @MockBean
    UserDetailsService userDetailsService;

    private String bearer(String user, String... roles) {
        return "Bearer " + tokens.issue(user, List.of(roles)).value();
    }

    private String student() {
        return bearer("student", "ROLE_STUDENT");
    }

    private String admin() {
        return bearer("admin", "ROLE_ADMIN");
    }

    private void stubServices() {
        when(courses.list(isNull(), any(PageQuery.class))).thenReturn(new PageResult<Course>(List.of(), 0));
        when(courses.findById(1)).thenReturn(Course.restore(1, "INFT3132", "Backend Framework", 5, 30, 0));
        when(courses.create(any())).thenReturn(Course.restore(9, "INFT4999", "Capstone Project", 6, 20, 0));
        when(enrollments.enroll(any())).thenReturn(
                Enrollment.restore(10, 2001, 1, LocalDateTime.of(2026, 9, 1, 9, 0), EnrollmentStatus.ENROLLED, 0));
        when(enrollments.listActiveByCourse(1)).thenReturn(List.of());
        when(notifications.listForStudent(77)).thenReturn(List.of());
        when(schedules.forCourse(1)).thenReturn(CourseSchedule.of("INFT3132", List.of()));
    }

    @Test
    void readingCoursesIsPublic() throws Exception {
        stubServices();
        mvc.perform(get("/api/v1/courses")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/courses/1")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/courses/1/schedule")).andExpect(status().isOk());
    }

    @Test
    void createCourseWithoutATokenIs401() throws Exception {
        mvc.perform(post("/api/v1/courses").contentType(MediaType.APPLICATION_JSON).content(NEW_COURSE))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createCourseAsStudentIs403() throws Exception {
        stubServices();
        mvc.perform(post("/api/v1/courses").header("Authorization", student())
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_COURSE))
                .andExpect(status().isForbidden());
    }

    @Test
    void createCourseAsAdminIs201() throws Exception {
        stubServices();
        mvc.perform(post("/api/v1/courses").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_COURSE))
                .andExpect(status().isCreated());
    }

    @Test
    void enrollWithoutATokenIs401() throws Exception {
        mvc.perform(post("/api/v1/enrollments").contentType(MediaType.APPLICATION_JSON).content(NEW_ENROLLMENT))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void enrollAsAdminIs403() throws Exception {
        stubServices();
        mvc.perform(post("/api/v1/enrollments").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_ENROLLMENT))
                .andExpect(status().isForbidden());
    }

    @Test
    void enrollAsStudentIs201() throws Exception {
        stubServices();
        mvc.perform(post("/api/v1/enrollments").header("Authorization", student())
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_ENROLLMENT))
                .andExpect(status().isCreated());
    }

    @Test
    void cancelWithoutATokenIs401ButAnyLoggedInUserMayCancel() throws Exception {
        stubServices();
        mvc.perform(delete("/api/v1/enrollments/7")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/enrollments/7").header("Authorization", student()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/enrollments/7").header("Authorization", admin()))
                .andExpect(status().isNoContent());
    }

    @Test
    void notificationsAndCourseEnrollmentsNeedAToken() throws Exception {
        stubServices();
        mvc.perform(get("/api/v1/students/77/notifications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/courses/1/enrollments")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/students/77/notifications").header("Authorization", student()))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/courses/1/enrollments").header("Authorization", student()))
                .andExpect(status().isOk());
    }

    @Test
    void denyByDefaultAnUnlistedPathIs401ForAnonymousAnd404ForALoggedInUser() throws Exception {
        mvc.perform(get("/api/v1/nothing-here")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/nothing-here").header("Authorization", student())).andExpect(status().isNotFound());
    }

    @Test
    void a401IsProblemJsonWithAWwwAuthenticateHeader() throws Exception {
        mvc.perform(get("/api/v1/students/77/notifications"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", containsString("Bearer")))
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Unauthorized"));
    }

    @Test
    void a403IsProblemJson() throws Exception {
        mvc.perform(post("/api/v1/courses").header("Authorization", student())
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_COURSE))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Forbidden"));
    }

    @Test
    void aGarbageTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/students/77/notifications").header("Authorization", "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anExpiredTokenIs401() throws Exception {
        Instant now = Instant.now();
        String token = sign(encoder, "course-enrollment", now.minus(2, ChronoUnit.HOURS), now.minus(1, ChronoUnit.HOURS));
        mvc.perform(get("/api/v1/students/77/notifications").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aTokenFromAnotherIssuerIs401() throws Exception {
        Instant now = Instant.now();
        String token = sign(encoder, "someone-else", now, now.plus(15, ChronoUnit.MINUTES));
        mvc.perform(get("/api/v1/students/77/notifications").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aTokenSignedWithAnotherKeyIs401() throws Exception {
        Instant now = Instant.now();
        String token = sign(encoderWithNewKey(), "course-enrollment", now, now.plus(15, ChronoUnit.MINUTES));
        mvc.perform(get("/api/v1/students/77/notifications").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aTamperedPayloadIs401() throws Exception {

        String[] student = tokens.issue("student", List.of("ROLE_STUDENT")).value().split("\\.");
        String[] admin = tokens.issue("admin", List.of("ROLE_ADMIN")).value().split("\\.");
        String forged = student[0] + "." + admin[1] + "." + student[2];
        mvc.perform(post("/api/v1/courses").header("Authorization", "Bearer " + forged)
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_COURSE))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anUnsignedTokenWithAlgNoneIs401() throws Exception {

        String unsigned = "eyJhbGciOiJub25lIn0.eyJzdWIiOiJhZG1pbiIsInJvbGVzIjpbIlJPTEVfQURNSU4iXX0.";
        mvc.perform(post("/api/v1/courses").header("Authorization", "Bearer " + unsigned)
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_COURSE))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginIsOpenAndReturnsTheToken() throws Exception {
        when(auth.login("student", "student123")).thenReturn(new IssuedToken("the.jwt.token", 900));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"student\",\"password\":\"student123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("the.jwt.token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900));
    }

    @Test
    void loginWithMissingFieldsIs400() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void wrongPasswordAndDisabledAccountGiveTheSame401() throws Exception {
        when(auth.login("student", "wrong")).thenThrow(new BadCredentialsException("Bad credentials"));
        when(auth.login("frozen", "student123")).thenThrow(new DisabledException("User is disabled"));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"student\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid username or password"));
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"frozen\",\"password\":\"student123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid username or password"));
    }

    private static String sign(JwtEncoder encoder, String issuer, Instant issuedAt, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer).subject("admin").issuedAt(issuedAt).expiresAt(expiresAt)
                .claim("roles", List.of("ROLE_ADMIN"))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
                .getTokenValue();
    }

    private static JwtEncoder encoderWithNewKey() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        RSAKey jwk = new RSAKey.Builder((RSAPublicKey) pair.getPublic())
                .privateKey((RSAPrivateKey) pair.getPrivate()).build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
    }
}
