package spring.sis1.enrollment.infra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import spring.sis1.enrollment.domain.EnrollmentStatus;

import java.time.LocalDateTime;

/**
 * Persistence model. The course is a plain column (course_id), not a @ManyToOne: the aggregate
 * refers to the course by id, so there is no lazy association and no N+1 to worry about.
 * The foreign key still exists in the database (V1).
 */
@Entity
@Table(name = "enrollment")
public class EnrollmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "course_id", nullable = false)
    private Long courseId;

    @Column(name = "enrolled_at", nullable = false)
    private LocalDateTime enrolledAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EnrollmentStatus status;

    // Optimistic lock: a save of a stale copy fails instead of overwriting newer data.
    @Version
    private long version;

    protected EnrollmentEntity() {
        // for Hibernate only
    }

    public EnrollmentEntity(Long id, Long studentId, Long courseId, LocalDateTime enrolledAt,
                            EnrollmentStatus status, long version) {
        this.id = id;
        this.studentId = studentId;
        this.courseId = courseId;
        this.enrolledAt = enrolledAt;
        this.status = status;
        this.version = version;
    }

    public Long getId() { return id; }
    public Long getStudentId() { return studentId; }
    public Long getCourseId() { return courseId; }
    public LocalDateTime getEnrolledAt() { return enrolledAt; }
    public EnrollmentStatus getStatus() { return status; }
    public long getVersion() { return version; }
}
