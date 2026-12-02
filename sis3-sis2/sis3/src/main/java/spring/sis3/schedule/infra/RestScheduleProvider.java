package spring.sis3.schedule.infra;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import spring.sis3.schedule.domain.CourseSchedule;
import spring.sis3.schedule.domain.ScheduleProvider;
import spring.sis3.schedule.domain.ScheduleRejectedException;
import spring.sis3.schedule.domain.ScheduleUnavailableException;

import java.util.List;

/**
 * Adapter: implements the ScheduleProvider port with HTTP (created in ScheduleClientConfig). Translates every remote failure into
 * ScheduleUnavailableException, so nothing from the remote side (status codes, stack traces) leaks upward.
 *
 * <pre>
 * remote 200            -> CourseSchedule
 * remote 404            -> empty schedule (nothing published for this course yet)
 * other 4xx            -> ScheduleRejectedException (a kind of ScheduleUnavailableException)
 * 5xx                   -> ScheduleUnavailableException
 * timeout / refused     -> ScheduleUnavailableException (ResourceAccessException)
 * unreadable body       -> ScheduleUnavailableException
 * </pre>
 *
 * <p>Resilience (SIS 3), configured under resilience4j.* in application.yml. The aspects wrap the method as
 * Retry( CircuitBreaker( call ) ): every attempt is counted by the breaker. While the breaker is open the call
 * fails at once (CallNotPermittedException) without touching the network and without being retried.
 * Whatever finally comes out is translated by {@link #unavailable} into our own exception, so the application
 * layer needs to know nothing about Resilience4j.
 */
public class RestScheduleProvider implements ScheduleProvider {

    private final RestClient client;

    public RestScheduleProvider(RestClient scheduleRestClient) {
        this.client = scheduleRestClient;
    }

    @Override
    @Retry(name = "schedule", fallbackMethod = "unavailable")
    @CircuitBreaker(name = "schedule")
    public CourseSchedule fetch(String courseCode) {
        try {
            RemoteSchedule remote = client.get()
                    .uri("/schedules/{code}", courseCode)
                    .retrieve()                                   // 4xx/5xx -> HttpStatusCodeException
                    .body(RemoteSchedule.class);
            if (remote == null || remote.sessions() == null) {
                return CourseSchedule.of(courseCode, List.of());
            }
            return CourseSchedule.of(courseCode, remote.sessions().stream()
                    .map(s -> new CourseSchedule.Session(s.day(), s.start(), s.end(), s.room()))
                    .toList());
        } catch (HttpClientErrorException.NotFound ex) {
            return CourseSchedule.of(courseCode, List.of());
        } catch (HttpClientErrorException ex) {
            // 4xx other than 404: our request is wrong; retrying cannot help
            throw new ScheduleRejectedException("Schedule service rejected the request: " + ex.getStatusCode(), ex);
        } catch (HttpStatusCodeException ex) {
            // 5xx
            throw new ScheduleUnavailableException("Schedule service answered " + ex.getStatusCode(), ex);
        } catch (ResourceAccessException ex) {
            // connect timeout, read timeout, connection refused, I/O error
            throw new ScheduleUnavailableException("Schedule service not reachable: " + ex.getMessage(), ex);
        } catch (RestClientException ex) {
            // e.g. a body that is not valid JSON
            throw new ScheduleUnavailableException("Unusable answer from schedule service: " + ex.getMessage(), ex);
        }
    }

    // Fallback of the Retry aspect: same parameters plus the Throwable, same return type. It is called after the last
    // failed attempt, or at once when the breaker is open. It never returns a value: the decision "what to show
    // instead" belongs to ScheduleService, this method only keeps the exception type of the port.
    @SuppressWarnings("unused")   // invoked by Resilience4j through reflection
    private CourseSchedule unavailable(String courseCode, Throwable cause) {
        if (cause instanceof ScheduleUnavailableException ex) {
            throw ex;
        }
        throw new ScheduleUnavailableException("Schedule call not permitted or failed: " + cause, cause);
    }

    // Wire format of the remote service. It is not our API and not our domain, so it stays private to the
    // adapter. Unknown fields are ignored: the remote side may add fields without breaking us.
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RemoteSchedule(List<RemoteSession> sessions) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RemoteSession(String day, String start, String end, String room) {
    }
}
