package spring.practice2.service;

import org.junit.jupiter.api.Test;
import spring.practice2.config.AppProperties;

import static org.assertj.core.api.Assertions.assertThat;

class TimeServiceTest {

    @Test
    void standardServiceReportsOnlyTheTime() {
        TimeService service = new StandardTimeService();

        assertThat(service.describe()).startsWith("Current time: ");
    }

    @Test
    void debugServiceIncludesAppProperties() {
        AppProperties properties = new AppProperties();
        properties.setName("Student Management");
        properties.setEnvironment("dev");
        properties.setMaxUsers(100);

        TimeService service = new DebugTimeService(properties);

        assertThat(service.describe())
                .contains("Student Management")
                .contains("dev")
                .contains("100");
    }
}
