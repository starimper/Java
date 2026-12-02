package spring.sis3.notification.infra;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import spring.sis3.enrollment.domain.StudentEnrolled;
import spring.sis3.enrollment.infra.kafka.EnrollmentEventsProducer;
import spring.sis3.enrollment.infra.kafka.EnrollmentTopics;
import spring.sis3.notification.app.NotificationService;
import spring.sis3.notification.infra.kafka.EnrollmentEventsListener;
import spring.sis3.notification.infra.kafka.NotificationKafkaConfig;
import spring.sis3.support.InMemoryNotificationRepository;
import spring.sis3.support.InMemoryProcessedEvents;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The whole Kafka flow against an in-JVM broker (no Docker): producer -> topic -> consumer, duplicates, and the
 * dead-letter topic for poison messages. The database is replaced by in-memory adapters, the real producer,
 * listener, serializers, topics and error handler are used.
 *
 * <p>Every test uses its own student / enrollment ids, because the broker and the context are shared by the
 * tests of this class.
 */
@SpringBootTest(
        classes = KafkaFlowIntegrationTest.Config.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "DB_PASSWORD=unused",
                "spring.autoconfigure.exclude="
                        + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                        + "org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration,"
                        + "org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration,"
                        + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
                        + "org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration,"
                        + "org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration,"
                        + "org.springframework.boot.autoconfigure.sql.init.SqlInitializationAutoConfiguration"
        })
@EmbeddedKafka(partitions = 3, bootstrapServersProperty = "spring.kafka.bootstrap-servers")
class KafkaFlowIntegrationTest {

    @Configuration
    @EnableAutoConfiguration
    @Import({EnrollmentTopics.class, NotificationKafkaConfig.class, EnrollmentEventsProducer.class,
            EnrollmentEventsListener.class, NotificationService.class})
    static class Config {

        @Bean
        InMemoryProcessedEvents processedEvents() {
            return new InMemoryProcessedEvents();
        }

        @Bean
        InMemoryNotificationRepository notificationRepository() {
            return new InMemoryNotificationRepository();
        }

        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    @Autowired
    EnrollmentEventsProducer producer;

    @Autowired
    InMemoryNotificationRepository notifications;

    @Autowired
    EmbeddedKafkaBroker broker;

    private static StudentEnrolled event(long enrollmentId, long studentId, long courseId) {
        return StudentEnrolled.of(enrollmentId, studentId, courseId, Instant.now());
    }

    @Test
    void aPublishedEventIsConsumedAndStoredAsANotification() {
        producer.publish(event(9001, 9001, 1));

        await().atMost(Duration.ofSeconds(20)).untilAsserted(
                () -> assertEquals(1, notifications.findByStudent(9001).size()));
    }

    @Test
    void aDuplicateDeliveryIsHandledOnlyOnce() {
        StudentEnrolled original = event(9002, 9002, 1);
        StudentEnrolled marker = event(9002, 9102, 1);        // same key (9002) -> same partition -> read AFTER the duplicates

        producer.publish(original);
        producer.publish(original);                           // the same eventId again, as after a redelivery
        producer.publish(original);
        producer.publish(marker);

        // once the marker is stored, the duplicates before it have certainly been seen
        await().atMost(Duration.ofSeconds(20)).untilAsserted(
                () -> assertEquals(1, notifications.findByStudent(9102).size()));
        assertEquals(1, notifications.findByStudent(9002).size());
    }

    @Test
    void anEventThatCanNeverBeProcessedGoesStraightToTheDeadLetterTopic() {
        producer.publish(event(9003, 0, 1));                  // studentId 0 -> InvalidEnrollmentEventException, not retried

        ConsumerRecord<String, String> dead = awaitDeadLetter("dlt-test-business",
                record -> record.value() != null && record.value().contains("\"enrollmentId\":9003"));

        assertEquals("9003", dead.key());
        assertNotNull(dead.headers().lastHeader(KafkaHeaders.DLT_EXCEPTION_FQCN));
        assertTrue(new String(dead.headers().lastHeader(KafkaHeaders.DLT_EXCEPTION_FQCN).value())
                .contains("InvalidEnrollmentEventException"));
        assertEquals(0, notifications.findByStudent(0).size());
    }

    @Test
    void aMessageThatIsNotJsonIsParkedInTheDeadLetterTopicUnchanged() {
        Map<String, Object> props = KafkaTestUtils.producerProps(broker);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        KafkaTemplate<String, String> rawProducer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(props));

        rawProducer.send(EnrollmentTopics.ENROLLED, "poison-key", "this is not json {{{");

        ConsumerRecord<String, String> dead = awaitDeadLetter("dlt-test-poison",
                record -> "poison-key".equals(record.key()));

        assertEquals("this is not json {{{", dead.value());   // the original bytes, not a re-serialized copy
        assertNotNull(dead.headers().lastHeader(KafkaHeaders.DLT_EXCEPTION_FQCN));
    }

    private ConsumerRecord<String, String> awaitDeadLetter(String groupId, Predicate<ConsumerRecord<String, String>> match) {
        Map<String, Object> props = KafkaTestUtils.consumerProps(groupId, "true", broker);   // auto.offset.reset=earliest
        try (Consumer<String, String> consumer = new DefaultKafkaConsumerFactory<>(
                props, new StringDeserializer(), new StringDeserializer()).createConsumer()) {
            consumer.subscribe(List.of(NotificationKafkaConfig.DLT));
            long deadline = System.currentTimeMillis() + 30_000;
            while (System.currentTimeMillis() < deadline) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (match.test(record)) {
                        return record;
                    }
                }
            }
        }
        throw new AssertionError("no matching record arrived in " + NotificationKafkaConfig.DLT);
    }
}
