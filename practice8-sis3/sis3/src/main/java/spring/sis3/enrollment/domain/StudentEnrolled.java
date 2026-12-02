package spring.sis3.enrollment.domain;

import java.time.Instant;
import java.util.UUID;

public record StudentEnrolled(UUID eventId, int version, long enrollmentId, long studentId, long courseId,
                              Instant occurredAt) {

    public static final int CURRENT_VERSION = 1;

    public static StudentEnrolled of(long enrollmentId, long studentId, long courseId, Instant occurredAt) {
        return new StudentEnrolled(UUID.randomUUID(), CURRENT_VERSION, enrollmentId, studentId, courseId, occurredAt);
    }
}
