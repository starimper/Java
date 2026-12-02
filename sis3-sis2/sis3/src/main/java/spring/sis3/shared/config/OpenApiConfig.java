package spring.sis3.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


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
