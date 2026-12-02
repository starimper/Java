package spring.sis3.course.web.dto;

public record CourseResponse(long id, String code, String title, int credits, int capacity, int enrolledCount) {
}
