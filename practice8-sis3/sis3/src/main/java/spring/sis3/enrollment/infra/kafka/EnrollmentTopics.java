package spring.sis3.enrollment.infra.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class EnrollmentTopics {

    public static final String ENROLLED = "enrollment.enrolled";

    @Bean
    public NewTopic enrollmentEnrolledTopic() {
        return TopicBuilder.name(ENROLLED).partitions(3).replicas(1).build();
    }
}
