package spring.practice2.service;

import org.junit.jupiter.api.Test;
import spring.practice2.config.AppProperties;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class CityTimeServiceTest {

    @Test
    void reportsTheConfiguredCityAndTime() {
        AppProperties properties = new AppProperties();
        properties.setCity("Almaty");

        Clock clock = Clock.fixed(Instant.parse("2026-09-21T04:00:00Z"), ZoneId.of("Asia/Almaty"));

        CityTimeService service = new CityTimeService(clock, properties);

        assertThat(service.describe())
                .contains("Almaty")
                .contains("2026-09-21T09:00"); // Asia/Almaty is UTC+5
    }
}
