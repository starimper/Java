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
                    .retrieve()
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

            throw new ScheduleRejectedException("Schedule service rejected the request: " + ex.getStatusCode(), ex);
        } catch (HttpStatusCodeException ex) {

            throw new ScheduleUnavailableException("Schedule service answered " + ex.getStatusCode(), ex);
        } catch (ResourceAccessException ex) {

            throw new ScheduleUnavailableException("Schedule service not reachable: " + ex.getMessage(), ex);
        } catch (RestClientException ex) {

            throw new ScheduleUnavailableException("Unusable answer from schedule service: " + ex.getMessage(), ex);
        }
    }

    @SuppressWarnings("unused")
    private CourseSchedule unavailable(String courseCode, Throwable cause) {
        if (cause instanceof ScheduleUnavailableException ex) {
            throw ex;
        }
        throw new ScheduleUnavailableException("Schedule call not permitted or failed: " + cause, cause);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RemoteSchedule(List<RemoteSession> sessions) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RemoteSession(String day, String start, String end, String room) {
    }
}
