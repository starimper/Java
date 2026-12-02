package spring.sis3.notification.infra.kafka;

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
import spring.sis3.enrollment.infra.kafka.EnrollmentTopics;
import spring.sis3.notification.domain.InvalidEnrollmentEventException;

import java.util.LinkedHashMap;
import java.util.Map;


@Configuration
public class NotificationKafkaConfig {

    public static final String DLT = EnrollmentTopics.ENROLLED + ".DLT";

     @Bean
    public NewTopic enrollmentEnrolledDltTopic() {
        return TopicBuilder.name(DLT).partitions(3).replicas(1).build();
    }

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
