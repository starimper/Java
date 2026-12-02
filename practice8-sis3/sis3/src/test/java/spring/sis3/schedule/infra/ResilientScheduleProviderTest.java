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

        for (int i = 0; i < 3; i++) {
            assertThrows(ScheduleUnavailableException.class, () -> provider.fetch("INFT3132"));
        }
        assertEquals(CircuitBreaker.State.OPEN, breaker.getState());

        long rejectedBefore = breaker.getMetrics().getNumberOfNotPermittedCalls();
        long failedBefore = breaker.getMetrics().getNumberOfFailedCalls();

        assertThrows(ScheduleUnavailableException.class, () -> provider.fetch("INFT3132"));

        assertEquals(rejectedBefore + 1, breaker.getMetrics().getNumberOfNotPermittedCalls());
        assertEquals(failedBefore, breaker.getMetrics().getNumberOfFailedCalls());
    }
}
