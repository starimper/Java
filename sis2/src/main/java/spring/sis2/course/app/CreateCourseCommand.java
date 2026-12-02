package spring.sis2.course.app;

public record CreateCourseCommand(String code, String title, int credits, int capacity) {
}
