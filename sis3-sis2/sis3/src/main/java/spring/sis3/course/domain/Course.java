package spring.sis3.course.domain;

import spring.sis3.shared.InvalidRequestException;

/**
 * Domain object: plain Java, no JPA, no Spring. It validates itself, so an invalid course
 * cannot exist no matter who creates it (controller, test, import job).
 * No setters: the only way in is create() for new courses and restore() for rows read from the DB.
 */
public class Course {

    public static final int MIN_CREDITS = 1;
    public static final int MAX_CREDITS = 6;

    private final Long id;
    private final String code;
    private final String title;
    private final int credits;
    private final int capacity;
    private final int enrolledCount;

    private Course(Long id, String code, String title, int credits, int capacity, int enrolledCount) {
        this.id = id;
        this.code = code;
        this.title = title;
        this.credits = credits;
        this.capacity = capacity;
        this.enrolledCount = enrolledCount;
    }

    /** A brand-new course: no id yet, no seats taken. */
    public static Course create(String code, String title, int credits, int capacity) {
        if (code == null || code.isBlank() || code.length() > 16) {
            throw new InvalidRequestException("Course code must be 1 to 16 characters");
        }
        if (title == null || title.isBlank() || title.length() > 150) {
            throw new InvalidRequestException("Course title must be 1 to 150 characters");
        }
        if (credits < MIN_CREDITS || credits > MAX_CREDITS) {
            throw new InvalidRequestException(
                    "Credits must be between " + MIN_CREDITS + " and " + MAX_CREDITS);
        }
        if (capacity <= 0) {
            throw new InvalidRequestException("Capacity must be positive");
        }
        return new Course(null, code, title, credits, capacity, 0);
    }

    /** Rebuilds a course that already exists in the database. The DB constraints guard these values. */
    public static Course restore(long id, String code, String title, int credits, int capacity, int enrolledCount) {
        return new Course(id, code, title, credits, capacity, enrolledCount);
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getTitle() { return title; }
    public int getCredits() { return credits; }
    public int getCapacity() { return capacity; }
    public int getEnrolledCount() { return enrolledCount; }
}
