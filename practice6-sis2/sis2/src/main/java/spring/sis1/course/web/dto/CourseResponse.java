package spring.sis1.course.web.dto;

/** What the API returns. Built by CourseApiMapper; knows nothing about the domain or JPA. */
public record CourseResponse(long id, String code, String title, int credits, int capacity, int enrolledCount) {
}
