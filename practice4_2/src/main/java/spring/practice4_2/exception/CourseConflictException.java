package spring.practice4_2.exception;

public class CourseConflictException extends RuntimeException {
    public CourseConflictException(String message) {
        super(message);
    }
}
