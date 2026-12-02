package spring.sis3.schedule.domain;

public interface ScheduleProvider {

    CourseSchedule fetch(String courseCode);
}
