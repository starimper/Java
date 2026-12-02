package spring.sis1.schedule.domain;

/**
 * The remote service answered with a 4xx other than 404: our request was wrong, so retrying cannot help
 * and the remote service is not unhealthy. A kind of "unavailable" for the caller (same fallback), but the
 * retry and the circuit breaker treat it differently.
 */
public class ScheduleRejectedException extends ScheduleUnavailableException {

    public ScheduleRejectedException(String message, Throwable cause) {
        super(message, cause);
    }
}
