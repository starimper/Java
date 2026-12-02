package spring.sis3.schedule.infra;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import spring.sis3.schedule.domain.ScheduleProvider;
import spring.sis3.schedule.domain.ScheduleUnavailableException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Proves that the Resilience4j aspects really wrap the adapter, with the settings from application.yml.
 * A small Spring context (no database, no Kafka, no web) with the real RestClient pointing at a port where nothing
 * listens, so every call fails at once with "connection refused".
 *
 * <pre>
 * retry:           max-attempts 2          -> one fetch = two attempts = two failed calls seen by the breaker
 * circuit breaker: 5 calls, 50 % failures  -> OPEN after the 5th failed call; then calls are rejected without
 *                                             touching the network, and NOT retried
 * </pre>
 */
@SpringBootTest(
        classes = ResilientScheduleProviderTest.Config.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "schedule.base-url=http://localhost:1",
                "DB_PASSWORD=unused",
                "spring.autoconfigure.exclude="
                        + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                        + "org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration,"
                        + "org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration,"
                        + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
                        + "org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration,"
                        + "org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration,"
                        + "org.springframework.boot.autoconfigure.sql.init.SqlInitializationAutoConfiguration,"
                        + "org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration"
        })
class ResilientScheduleProviderTest {

    @Configuration
    @EnableAutoConfiguration
    @Import(ScheduleClientConfig.class)
    static class Config {
    }

    @Autowired
    ScheduleProvider provider;

    @Autowired
    CircuitBreakerRegistry registry;

    private CircuitBreaker breaker;

    @BeforeEach
    void freshBreaker() {
        breaker = registry.circuitBreaker("schedule");
        breaker.reset();
    }

    @Test
    void oneFetchMakesTwoAttemptsBecauseOfTheRetry() {
        assertThrows(ScheduleUnavailableException.class, () -> provider.fetch("INFT3132"));

        assertEquals(2, breaker.getMetrics().getNumberOfFailedCalls());
        assertEquals(CircuitBreaker.State.CLOSED, breaker.getState());
    }

    @Test
    void afterEnoughFailuresTheBreakerOpensAndRejectsCallsWithoutRetrying() {
        // 3 fetches = 5 real failed calls (the 6th attempt is already rejected) -> minimum-number-of-calls reached
        for (int i = 0; i < 3; i++) {
            assertThrows(ScheduleUnavailableException.class, () -> provider.fetch("INFT3132"));
        }
        assertEquals(CircuitBreaker.State.OPEN, breaker.getState());

        long rejectedBefore = breaker.getMetrics().getNumberOfNotPermittedCalls();
        long failedBefore = breaker.getMetrics().getNumberOfFailedCalls();

        // the caller still gets OUR exception (the fallback translates CallNotPermittedException)
        assertThrows(ScheduleUnavailableException.class, () -> provider.fetch("INFT3132"));

        assertEquals(rejectedBefore + 1, breaker.getMetrics().getNumberOfNotPermittedCalls());   // one rejection: not retried
        assertEquals(failedBefore, breaker.getMetrics().getNumberOfFailedCalls());                // the network was not touched
    }
}
