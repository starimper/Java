package spring.sis1.schedule.infra;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Bound from the "schedule" section of application.yml: address and the two timeouts. */
@ConfigurationProperties(prefix = "schedule")
public record ScheduleProperties(String baseUrl, Duration connectTimeout, Duration readTimeout) {
}
