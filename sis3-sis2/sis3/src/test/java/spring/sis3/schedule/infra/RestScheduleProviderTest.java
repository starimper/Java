package spring.sis3.schedule.infra;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import spring.sis3.schedule.domain.CourseSchedule;
import spring.sis3.schedule.domain.ScheduleRejectedException;
import spring.sis3.schedule.domain.ScheduleUnavailableException;

import java.net.SocketTimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * The adapter against a mock server: no network, no Spring context. Every remote failure must come out
 * as a ScheduleUnavailableException (or an empty schedule for 404), never as a raw Spring exception.
 */
class RestScheduleProviderTest {

    private MockRestServiceServer server;
    private RestScheduleProvider provider;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://schedule");
        server = MockRestServiceServer.bindTo(builder).build();
        provider = new RestScheduleProvider(builder.build());
    }

    @Test
    void mapsASuccessfulAnswerToTheDomainObject() {
        server.expect(requestTo("http://schedule/schedules/INFT3132"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"sessions":[{"day":"MONDAY","start":"10:00","end":"11:50","room":"435"}]}
                        """, MediaType.APPLICATION_JSON));

        CourseSchedule schedule = provider.fetch("INFT3132");

        assertTrue(schedule.available());
        assertEquals("INFT3132", schedule.courseCode());
        assertEquals(1, schedule.sessions().size());
        assertEquals("MONDAY", schedule.sessions().get(0).day());
        assertEquals("435", schedule.sessions().get(0).room());
        server.verify();
    }

    @Test
    void ignoresFieldsItDoesNotKnow() {
        server.expect(requestTo("http://schedule/schedules/INFT3132"))
                .andRespond(withSuccess("""
                        {"version":2,"sessions":[{"day":"MONDAY","start":"10:00","end":"11:50","room":"435","teacher":"X"}]}
                        """, MediaType.APPLICATION_JSON));

        assertEquals(1, provider.fetch("INFT3132").sessions().size());
    }

    @Test
    void remote404MeansNothingPublishedYetNotAFailure() {
        server.expect(requestTo("http://schedule/schedules/INFT9999"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        CourseSchedule schedule = provider.fetch("INFT9999");

        assertTrue(schedule.available());
        assertTrue(schedule.sessions().isEmpty());
    }

    @Test
    void remote5xxBecomesUnavailable() {
        server.expect(requestTo("http://schedule/schedules/INFT3132")).andRespond(withServerError());

        assertThrows(ScheduleUnavailableException.class, () -> provider.fetch("INFT3132"));
    }

    @Test
    void otherRemote4xxBecomesRejectedWhichIsAKindOfUnavailable() {
        server.expect(requestTo("http://schedule/schedules/INFT3132")).andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThrows(ScheduleRejectedException.class, () -> provider.fetch("INFT3132"));
    }

    @Test
    void aTimeoutOrIoErrorBecomesUnavailable() {
        server.expect(requestTo("http://schedule/schedules/INFT3132"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        ScheduleUnavailableException ex =
                assertThrows(ScheduleUnavailableException.class, () -> provider.fetch("INFT3132"));
        assertTrue(ex.getMessage().contains("not reachable"));
    }

    @Test
    void anUnreadableBodyBecomesUnavailable() {
        server.expect(requestTo("http://schedule/schedules/INFT3132"))
                .andRespond(withSuccess("this is not json", MediaType.APPLICATION_JSON));

        assertThrows(ScheduleUnavailableException.class, () -> provider.fetch("INFT3132"));
    }

    @Test
    void aBodyWithoutSessionsGivesAnEmptyScheduleThatIsStillAvailable() {
        server.expect(requestTo("http://schedule/schedules/INFT3132"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        CourseSchedule schedule = provider.fetch("INFT3132");

        assertTrue(schedule.available());
        assertTrue(schedule.sessions().isEmpty());
    }
}
