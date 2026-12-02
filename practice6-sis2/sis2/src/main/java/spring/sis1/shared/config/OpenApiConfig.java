package spring.sis1.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Global OpenAPI settings (Practice 6). springdoc builds the paths and schemas from the controllers;
 * this class only adds the API title/version and one group per API version (a "v1" entry in the
 * Swagger UI dropdown, so a future /api/v2 gets its own group).
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI courseEnrollmentApi() {
        return new OpenAPI().info(new Info()
                .title("Course Enrollment API")
                .version("1.0.0")
                .description("Courses, enrollments and a course schedule fetched from an external service. "
                        + "Errors are application/problem+json (RFC 9457)."));
    }

    @Bean
    public GroupedOpenApi v1() {
        return GroupedOpenApi.builder().group("v1").pathsToMatch("/api/v1/**").build();
    }
}
