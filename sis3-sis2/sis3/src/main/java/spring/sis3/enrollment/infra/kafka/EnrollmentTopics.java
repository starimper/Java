package spring.sis3.enrollment.infra.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/** Topics owned by the enrollment feature. KafkaAdmin creates them at startup if they do not exist. */
@Configuration
public class EnrollmentTopics {

    /** Name of the topic with StudentEnrolled events. */
    public static final String ENROLLED = "enrollment.enrolled";

    /**
     * 3 partitions: events with the same key (enrollment id) always land in the same partition, so they stay in
     * order, and up to 3 consumers of one group can work in parallel. The partition count is chosen up front
     * because adding partitions later remaps the keys. replicas(1) is enough for one local broker.
     */
    @Bean
    public NewTopic enrollmentEnrolledTopic() {
        return TopicBuilder.name(ENROLLED).partitions(3).replicas(1).build();
    }
}
