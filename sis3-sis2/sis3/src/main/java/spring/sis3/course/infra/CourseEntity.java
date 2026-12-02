package spring.sis3.course.infra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Persistence model: JPA annotations live here and only here. Never leaves the infra package. */
@Entity
@Table(name = "course")
public class CourseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 16)
    private String code;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false)
    private int credits;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "enrolled_count", nullable = false)
    private int enrolledCount;

    protected CourseEntity() {
        // for Hibernate only
    }

    public CourseEntity(Long id, String code, String title, int credits, int capacity, int enrolledCount) {
        this.id = id;
        this.code = code;
        this.title = title;
        this.credits = credits;
        this.capacity = capacity;
        this.enrolledCount = enrolledCount;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getTitle() { return title; }
    public int getCredits() { return credits; }
    public int getCapacity() { return capacity; }
    public int getEnrolledCount() { return enrolledCount; }
}
