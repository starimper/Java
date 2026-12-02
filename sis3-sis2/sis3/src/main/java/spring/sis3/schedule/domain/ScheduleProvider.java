package spring.sis3.schedule.domain;

/**
 * Port to the external schedule service. The domain and the application layer know only this
 * interface, not HTTP: the REST adapter lives in infra, tests plug in a lambda.
 */
public interface ScheduleProvider {

    /**
     * @return the schedule of the course; an empty one if the service has none published
     * @throws ScheduleUnavailableException if the service is down, too slow or answered with an error
     */
    CourseSchedule fetch(String courseCode);
}
