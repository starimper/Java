package spring.sis1.course.app;

/** Input of the "create course" use case. Plain data, independent of the HTTP request shape. */
public record CreateCourseCommand(String code, String title, int credits, int capacity) {
}
