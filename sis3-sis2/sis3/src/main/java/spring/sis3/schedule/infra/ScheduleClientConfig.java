package spring.sis3.schedule.infra;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import spring.sis3.schedule.domain.ScheduleProvider;

/**
 * Builds the RestClient for the schedule service and the ScheduleProvider on top of it (retry and circuit breaker come from the annotations on RestScheduleProvider). Both timeouts are set explicitly, from
 * configuration: without them a hung remote service would block a Tomcat thread forever.
 */
@Configuration
@EnableConfigurationProperties(ScheduleProperties.class)
public class ScheduleClientConfig {

    @Bean
    public RestClient scheduleRestClient(RestClient.Builder builder, ScheduleProperties properties) {
        ClientHttpRequestFactorySettings settings = ClientHttpRequestFactorySettings.DEFAULTS
                .withConnectTimeout(properties.connectTimeout())
                .withReadTimeout(properties.readTimeout());
        return builder
                .baseUrl(properties.baseUrl())
                .requestFactory(ClientHttpRequestFactories.get(settings))
                .defaultHeader("X-Client", "course-enrollment")
                .build();
    }

    /** The one ScheduleProvider of the application. Being a Spring bean is what lets the Resilience4j aspects wrap it. */
    @Bean
    public ScheduleProvider scheduleProvider(RestClient scheduleRestClient) {
        return new RestScheduleProvider(scheduleRestClient);
    }
}
