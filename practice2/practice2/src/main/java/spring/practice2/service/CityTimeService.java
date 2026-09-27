package spring.practice2.service;

import org.springframework.stereotype.Service;
import spring.practice2.config.AppProperties;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Backs /get/time/city. Both dependencies arrive through the constructor:
 * the Clock bean (registered in TimeConfig, scoped to app.city) and
 * AppProperties (only used here to print the city's name).
 */
@Service
public class CityTimeService {

    private final Clock clock;
    private final AppProperties properties;

    public CityTimeService(Clock clock, AppProperties properties) {
        this.clock = clock;
        this.properties = properties;
    }

    public String describe() {
        return "Current time in " + properties.getCity() + ": " + LocalDateTime.now(clock);
    }
}
