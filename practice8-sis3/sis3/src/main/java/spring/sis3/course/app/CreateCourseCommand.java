package spring.sis3.course.app;

public record CreateCourseCommand(String code, String title, int credits, int capacity) {
}
