package spring.sis1.enrollment.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain event: "a student has been enrolled". Named in the past tense because it is a fact that cannot be
 * rejected. Published on Kafka as JSON; it outlives the code that wrote it, so only OPTIONAL fields may be added
 * later (bump {@code version} when the meaning changes), never rename or remove one.
 *
 * @param eventId      unique per event: consumers use it to ignore duplicates (Kafka delivers at least once)
 * @param version      schema version of this event
 * @param enrollmentId the aggregate id; it is also the Kafka key, so all events of one enrollment stay in order
 * @param occurredAt   when the enrollment happened, from the application clock
 */
public record StudentEnrolled(UUID eventId, int version, long enrollmentId, long studentId, long courseId,
                              Instant occurredAt) {

    public static final int CURRENT_VERSION = 1;

    public static StudentEnrolled of(long enrollmentId, long studentId, long courseId, Instant occurredAt) {
        return new StudentEnrolled(UUID.randomUUID(), CURRENT_VERSION, enrollmentId, studentId, courseId, occurredAt);
    }
}
