package spring.sis2.course.web.dto;

public record CourseResponse(long id, String code, String title, int credits, int capacity, int enrolledCount) {
}
