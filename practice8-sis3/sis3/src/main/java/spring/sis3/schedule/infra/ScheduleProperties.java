package spring.sis3.schedule.infra;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "schedule")
public record ScheduleProperties(String baseUrl, Duration connectTimeout, Duration readTimeout) {
}
