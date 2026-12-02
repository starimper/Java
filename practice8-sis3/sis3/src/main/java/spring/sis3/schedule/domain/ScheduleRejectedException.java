package spring.sis3.schedule.domain;

public class ScheduleRejectedException extends ScheduleUnavailableException {

    public ScheduleRejectedException(String message, Throwable cause) {
        super(message, cause);
    }
}
