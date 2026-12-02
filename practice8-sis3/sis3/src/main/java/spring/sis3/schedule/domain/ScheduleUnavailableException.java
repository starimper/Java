package spring.sis3.schedule.domain;

public class ScheduleUnavailableException extends RuntimeException {

    public ScheduleUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
