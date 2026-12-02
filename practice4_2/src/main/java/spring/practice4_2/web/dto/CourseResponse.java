package spring.practice4_2.web.dto;

import spring.practice4_2.domain.Course;

public record CourseResponse(long id, String code, String title, int credits, int capacity, int enrolledCount) {

    public static CourseResponse from(Course course) {
        return new CourseResponse(course.getId(), course.getCode(), course.getTitle(),
                course.getCredits(), course.getCapacity(), course.getEnrolledCount());
    }
}
