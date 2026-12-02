package spring.sis3.schedule.domain;

/** Our own exception for "the remote schedule service failed"; no remote status code or stack trace leaks out. */
public class ScheduleUnavailableException extends RuntimeException {

    public ScheduleUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
