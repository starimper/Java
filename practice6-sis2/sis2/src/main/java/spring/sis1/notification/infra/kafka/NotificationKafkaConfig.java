package spring.sis1.notification.infra.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;
import spring.sis1.enrollment.infra.kafka.EnrollmentTopics;
import spring.sis1.notification.domain.InvalidEnrollmentEventException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Error handling of the consumer: retry with a back-off, then park the record in a dead-letter topic (DLT) and
 * move on, so one poison message cannot block its partition forever.
 *
 * <pre>
 * listener throws -> not committed -> retried 2 more times, 1 s apart -> published to enrollment.enrolled.DLT
 * not retried at all: InvalidEnrollmentEventException and records that cannot be deserialized
 * </pre>
 */
@Configuration
public class NotificationKafkaConfig {

    public static final String DLT = EnrollmentTopics.ENROLLED + ".DLT";

    /**
     * The recoverer publishes to the SAME partition number as the failed record, so the DLT needs at least as
     * many partitions as the main topic (otherwise sending to partition 2 of a 1-partition topic fails).
     */
    @Bean
    public NewTopic enrollmentEnrolledDltTopic() {
        return TopicBuilder.name(DLT).partitions(3).replicas(1).build();
    }

    /**
     * Boot wires a CommonErrorHandler bean into every listener container.
     *
     * <p>Two templates, because two kinds of value reach the DLT: a normal record whose value is a StudentEnrolled
     * object (serialized to JSON by the application's KafkaTemplate), and a record that could not be deserialized,
     * whose value is the original raw bytes. The bytes must go out unchanged: JSON-serializing a byte[] would
     * turn the poison message into a base64 string. The recoverer picks the template by the type of the value.
     */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<Object, Object> jsonTemplate, KafkaProperties properties) {
        Map<String, Object> rawProducerProperties = Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, properties.getBootstrapServers(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class,
                ProducerConfig.ACKS_CONFIG, "all");
        KafkaTemplate<String, byte[]> bytesTemplate =
                new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(rawProducerProperties));

        Map<Class<?>, KafkaOperations<?, ?>> templates = new LinkedHashMap<>();   // order matters: first match wins
        templates.put(byte[].class, bytesTemplate);
        templates.put(Object.class, jsonTemplate);

        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(templates);   // -> <topic>.DLT
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, new FixedBackOff(1000L, 2));
        handler.addNotRetryableExceptions(InvalidEnrollmentEventException.class);
        return handler;
    }
}
