package spring.sis3.schedule.domain;

import java.util.List;

/**
 * Timetable of one course. available = false is the honest "degraded" answer used when the external
 * schedule service cannot be reached: the caller still gets a valid object, and knows it is not real data.
 */
public record CourseSchedule(String courseCode, boolean available, List<Session> sessions) {

    /** One weekly class, e.g. MONDAY 10:00-11:50 in room 435. */
    public record Session(String day, String start, String end, String room) {
    }

    public CourseSchedule {
        sessions = List.copyOf(sessions);
    }

    public static CourseSchedule of(String courseCode, List<Session> sessions) {
        return new CourseSchedule(courseCode, true, sessions);
    }

    /** The fallback value: no sessions, flagged as not available. */
    public static CourseSchedule unavailable(String courseCode) {
        return new CourseSchedule(courseCode, false, List.of());
    }
}
