package spring.practice2.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import spring.practice2.config.AppProperties;

import java.time.LocalDateTime;


@Service
@ConditionalOnProperty(prefix = "app", name = "debug", havingValue = "true")
public class DebugTimeService implements TimeService {

    private final AppProperties properties;

    public DebugTimeService(AppProperties properties) {
        this.properties = properties;
    }

    @Override
    public String describe() {
        return "Current time: " + LocalDateTime.now()
                + " [debug: app=" + properties.getName()
                + ", env=" + properties.getEnvironment()
                + ", maxUsers=" + properties.getMaxUsers() + "]";
    }
}
