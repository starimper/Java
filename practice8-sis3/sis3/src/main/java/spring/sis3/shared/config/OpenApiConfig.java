package spring.sis3.shared.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration

@SecurityScheme(name = OpenApiConfig.BEARER, type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {

    public static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI courseEnrollmentApi() {
        return new OpenAPI().info(new Info()
                .title("Course Enrollment API")
                .version("1.0.0")
                .description("Courses, enrollments and a course schedule fetched from an external service. "
                        + "Errors are application/problem+json (RFC 9457). Reading courses is public; everything else needs "
                        + "a JWT from POST /api/v1/auth/login (Authorize button)."));
    }

    @Bean
    public GroupedOpenApi v1() {
        return GroupedOpenApi.builder().group("v1").pathsToMatch("/api/v1/**").build();
    }
}
