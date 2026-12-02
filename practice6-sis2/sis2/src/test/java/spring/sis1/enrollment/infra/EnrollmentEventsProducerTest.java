package spring.sis1.enrollment.infra;

import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import spring.sis1.enrollment.domain.StudentEnrolled;
import spring.sis1.enrollment.infra.kafka.EnrollmentEventsProducer;
import spring.sis1.enrollment.infra.kafka.EnrollmentTopics;
import spring.sis1.enrollment.infra.kafka.EventPublishException;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EnrollmentEventsProducerTest {

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, StudentEnrolled> kafka = mock(KafkaTemplate.class);
    private final EnrollmentEventsProducer producer = new EnrollmentEventsProducer(kafka);

    private final StudentEnrolled event = StudentEnrolled.of(42, 77, 1, Instant.parse("2026-11-17T10:00:00Z"));

    private SendResult<String, StudentEnrolled> confirmed() {
        return new SendResult<>(null, new RecordMetadata(new TopicPartition(EnrollmentTopics.ENROLLED, 1), 0, 0, 0L, 0, 0));
    }

    @Test
    void sendsToTheEnrollmentTopicWithTheEnrollmentIdAsKey() {
        when(kafka.send(anyString(), anyString(), any())).thenReturn(CompletableFuture.completedFuture(confirmed()));

        producer.publish(event);

        ArgumentCaptor<String> topic = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<StudentEnrolled> value = ArgumentCaptor.forClass(StudentEnrolled.class);
        verify(kafka).send(topic.capture(), key.capture(), value.capture());
        assertEquals(EnrollmentTopics.ENROLLED, topic.getValue());
        assertEquals("42", key.getValue());                      // key = aggregate id: same enrollment, same partition
        assertSame(event, value.getValue());
    }

    @Test
    void aSendThatKafkaDoesNotConfirmIsReportedToTheCaller() {
        CompletableFuture<SendResult<String, StudentEnrolled>> failed = new CompletableFuture<>();
        failed.completeExceptionally(new RuntimeException("broker down"));
        when(kafka.send(anyString(), anyString(), any())).thenReturn(failed);

        // the outbox relay relies on this exception: no exception = it may mark the row as published
        assertThrows(EventPublishException.class, () -> producer.publish(event));
    }

    @Test
    void aSynchronousFailureIsReportedToTheCaller() {
        when(kafka.send(anyString(), anyString(), any())).thenThrow(new IllegalStateException("serializer broke"));

        assertThrows(IllegalStateException.class, () -> producer.publish(event));
    }
}
