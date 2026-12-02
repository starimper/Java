package spring.sis3.schedule.infra;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import spring.sis3.schedule.domain.ScheduleProvider;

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

    @Bean
    public ScheduleProvider scheduleProvider(RestClient scheduleRestClient) {
        return new RestScheduleProvider(scheduleRestClient);
    }
}
