package spring.sis1.enrollment.infra;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import spring.sis1.enrollment.domain.StudentEnrolled;
import spring.sis1.enrollment.infra.kafka.EnrollmentEventsProducer;
import spring.sis1.enrollment.infra.kafka.EventPublishException;
import spring.sis1.enrollment.infra.outbox.OutboxMessage;
import spring.sis1.enrollment.infra.outbox.OutboxRecorder;
import spring.sis1.enrollment.infra.outbox.OutboxRelay;
import spring.sis1.enrollment.infra.outbox.OutboxRepository;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Recorder and relay without Spring, Kafka or a database: the outbox rules only. */
class OutboxRelayTest {

    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final OutboxRepository outbox = mock(OutboxRepository.class);
    private final EnrollmentEventsProducer producer = mock(EnrollmentEventsProducer.class);
    private final OutboxRelay relay = new OutboxRelay(outbox, producer, mapper, 50);

    private final StudentEnrolled first = StudentEnrolled.of(1, 77, 1, Instant.parse("2026-11-17T10:00:00Z"));
    private final StudentEnrolled second = StudentEnrolled.of(2, 78, 1, Instant.parse("2026-11-17T10:00:01Z"));
    private final StudentEnrolled third = StudentEnrolled.of(3, 79, 1, Instant.parse("2026-11-17T10:00:02Z"));

    private OutboxMessage row(long id, StudentEnrolled event) throws Exception {
        return new OutboxMessage(id, "enrollment.enrolled", String.valueOf(event.enrollmentId()),
                mapper.writeValueAsString(event));
    }

    @Test
    void recorderWritesTheEventAsJsonWithTheEnrollmentIdAsKey() throws Exception {
        new OutboxRecorder(outbox, mapper).on(first);

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(outbox).add(eq(first.eventId()), eq("enrollment.enrolled"), eq("1"), json.capture());
        assertEquals(first, mapper.readValue(json.getValue(), StudentEnrolled.class));   // lossless round trip
    }

    @Test
    void relaySendsRowsInOrderAndMarksEachOneAfterTheSend() throws Exception {
        when(outbox.lockUnpublished(50)).thenReturn(List.of(row(10, first), row(11, second)));

        assertEquals(2, relay.relayBatch());

        var order = inOrder(producer, outbox);
        order.verify(producer).publish(first);
        order.verify(outbox).markPublished(10);
        order.verify(producer).publish(second);
        order.verify(outbox).markPublished(11);
    }

    @Test
    void relayStopsAtTheFirstFailureAndKeepsTheRestForTheNextRun() throws Exception {
        when(outbox.lockUnpublished(50)).thenReturn(List.of(row(10, first), row(11, second), row(12, third)));
        doNothing().when(producer).publish(first);
        doThrow(new EventPublishException("broker down", null)).when(producer).publish(second);

        assertEquals(1, relay.relayBatch());

        verify(outbox).markPublished(10);
        verify(outbox, never()).markPublished(11);                 // failed: stays unpublished
        verify(outbox, never()).markPublished(12);                 // never tried: order is kept
        verify(producer, never()).publish(third);
    }

    @Test
    void nothingToSendDoesNothing() {
        when(outbox.lockUnpublished(anyInt())).thenReturn(List.of());

        assertEquals(0, relay.relayBatch());

        verify(producer, never()).publish(any());
        verify(outbox, never()).markPublished(anyLong());
        verify(outbox, never()).add(any(), anyString(), anyString(), anyString());
    }
}
