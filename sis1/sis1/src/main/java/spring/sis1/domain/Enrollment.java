package spring.sis1.domain;

import java.time.LocalDateTime;

public class Enrollment {
    private final long id;
    private final long studentId;
    private final long courseId;
    private final LocalDateTime enrolledAt;
    private EnrollmentStatus status;

    public Enrollment(long id, long studentId, long courseId, LocalDateTime enrolledAt, EnrollmentStatus status) {
        this.id = id;
        this.studentId = studentId;
        this.courseId = courseId;
        this.enrolledAt = enrolledAt;
        this.status = status;
    }

    public long getId() { return id; }
    public long getStudentId() { return studentId; }
    public long getCourseId() { return courseId; }
    public LocalDateTime getEnrolledAt() { return enrolledAt; }
    public EnrollmentStatus getStatus() { return status; }
    public void setStatus(EnrollmentStatus status) { this.status = status; }
}