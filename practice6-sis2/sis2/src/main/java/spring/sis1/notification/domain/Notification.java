package spring.sis1.notification.domain;

import java.time.Instant;

/** A message for a student. id is null until the notification is stored. */
public record Notification(Long id, long studentId, long courseId, String message, Instant createdAt) {

    public static Notification enrolled(long studentId, long courseId, long enrollmentId, Instant now) {
        return new Notification(null, studentId, courseId,
                "You are enrolled in course " + courseId + " (enrollment " + enrollmentId + ")", now);
    }
}
