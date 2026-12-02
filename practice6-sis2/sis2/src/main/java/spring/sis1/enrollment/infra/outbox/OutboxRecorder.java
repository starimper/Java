package spring.sis1.enrollment.infra.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import spring.sis1.enrollment.domain.StudentEnrolled;
import spring.sis1.enrollment.infra.kafka.EnrollmentTopics;

/**
 * Writes the outbox row. A plain {@code @EventListener} runs synchronously on the publisher's thread, i.e. INSIDE the
 * transaction of EnrollmentService, so the row is committed (or rolled back) together with the enrollment.
 * MANDATORY makes a call without a transaction fail loudly instead of silently writing a row that could be orphaned.
 */
@Component
public class OutboxRecorder {

    private final OutboxRepository outbox;
    private final ObjectMapper mapper;

    public OutboxRecorder(OutboxRepository outbox, ObjectMapper mapper) {
        this.outbox = outbox;
        this.mapper = mapper;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void on(StudentEnrolled event) {
        try {
            outbox.add(event.eventId(), EnrollmentTopics.ENROLLED, String.valueOf(event.enrollmentId()),
                    mapper.writeValueAsString(event));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot serialize " + event.eventId(), ex);   // rolls the enrollment back
        }
    }
}
