package spring.sis3.notification.domain;

import java.time.Instant;

public record Notification(Long id, long studentId, long courseId, String message, Instant createdAt) {

    public static Notification enrolled(long studentId, long courseId, long enrollmentId, Instant now) {
        return new Notification(null, studentId, courseId,
                "You are enrolled in course " + courseId + " (enrollment " + enrollmentId + ")", now);
    }
}
