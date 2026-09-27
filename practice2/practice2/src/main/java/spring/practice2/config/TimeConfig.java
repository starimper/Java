package spring.practice2.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;


@Configuration
public class TimeConfig {

    @Bean
    Clock cityClock(AppProperties properties) {
        return Clock.system(zoneFor(properties.getCity()));
    }

    private ZoneId zoneFor(String city) {
        if (city == null) {
            return ZoneId.systemDefault();
        }
        return switch (city.trim().toLowerCase()) {
            case "almaty" -> ZoneId.of("Asia/Almaty");
            case "moscow" -> ZoneId.of("Europe/Moscow");
            default -> ZoneId.systemDefault();
        };
    }
}
