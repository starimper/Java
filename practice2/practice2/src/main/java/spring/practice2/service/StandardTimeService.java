package spring.practice2.service;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Always registered. @Primary so it wins whenever something asks for a
 * single TimeService without a @Qualifier - including when DebugTimeService
 * (below) isn't active on the current profile.
 */
@Service
@Primary
public class StandardTimeService implements TimeService {

    @Override
    public String describe() {
        return "Current time: " + LocalDateTime.now();
    }
}
