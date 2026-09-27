package spring.sis1.web.dto;

import spring.sis1.domain.Course;

public record CourseResponse(long id, String code, String title, int credits, int capacity, int enrolledCount) {

    public static CourseResponse from(Course course, int enrolledCount) {
        return new CourseResponse(course.getId(), course.getCode(), course.getTitle(),
                course.getCredits(), course.getCapacity(), enrolledCount);
    }
}