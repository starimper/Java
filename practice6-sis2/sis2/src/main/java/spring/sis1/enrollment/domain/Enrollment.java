package spring.sis1.enrollment.domain;

import java.time.LocalDateTime;

/**
 * Aggregate root of the enrollment context. It guards its own status rules, so they do not
 * have to be repeated in services and controllers. Plain Java: no JPA, no Spring.
 *
 * It refers to the course by id only (no Course object): no lazy graphs and no coupling.
 * "version" is carried through so the persistence layer can detect a stale copy (optimistic lock).
 */
public class Enrollment {

    private final Long id;
    private final long studentId;
    private final long courseId;
    private final LocalDateTime enrolledAt;
    private final long version;
    private EnrollmentStatus status;

    private Enrollment(Long id, long studentId, long courseId, LocalDateTime enrolledAt,
                       EnrollmentStatus status, long version) {
        this.id = id;
        this.studentId = studentId;
        this.courseId = courseId;
        this.enrolledAt = enrolledAt;
        this.status = status;
        this.version = version;
    }

    /** A new, active enrollment (not stored yet, so no id). */
    public static Enrollment start(long studentId, long courseId, LocalDateTime now) {
        return new Enrollment(null, studentId, courseId, now, EnrollmentStatus.ENROLLED, 0);
    }

    /** Rebuilds an enrollment that already exists in the database. */
    public static Enrollment restore(long id, long studentId, long courseId, LocalDateTime enrolledAt,
                                     EnrollmentStatus status, long version) {
        return new Enrollment(id, studentId, courseId, enrolledAt, status, version);
    }

    public boolean isActive() {
        return status == EnrollmentStatus.ENROLLED;
    }

    /** CANCELLED -> ENROLLED. The caller must already have taken a seat. */
    public void activate() {
        if (isActive()) {
            throw new EnrollmentConflictException(
                    "Enrollment " + id + " is already active", "ALREADY_ENROLLED", id);
        }
        status = EnrollmentStatus.ENROLLED;
    }

    /** ENROLLED -> CANCELLED. The caller must give the seat back. */
    public void cancel() {
        if (!isActive()) {
            throw new EnrollmentConflictException(
                    "Enrollment " + id + " is already cancelled", "ALREADY_CANCELLED", null);
        }
        status = EnrollmentStatus.CANCELLED;
    }

    public Long getId() { return id; }
    public long getStudentId() { return studentId; }
    public long getCourseId() { return courseId; }
    public LocalDateTime getEnrolledAt() { return enrolledAt; }
    public EnrollmentStatus getStatus() { return status; }
    public long getVersion() { return version; }
}
