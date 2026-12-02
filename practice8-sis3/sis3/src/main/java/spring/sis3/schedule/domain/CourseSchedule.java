package spring.sis3.schedule.domain;

import java.util.List;

public record CourseSchedule(String courseCode, boolean available, List<Session> sessions) {

    public record Session(String day, String start, String end, String room) {
    }

    public CourseSchedule {
        sessions = List.copyOf(sessions);
    }

    public static CourseSchedule of(String courseCode, List<Session> sessions) {
        return new CourseSchedule(courseCode, true, sessions);
    }

    public static CourseSchedule unavailable(String courseCode) {
        return new CourseSchedule(courseCode, false, List.of());
    }
}
