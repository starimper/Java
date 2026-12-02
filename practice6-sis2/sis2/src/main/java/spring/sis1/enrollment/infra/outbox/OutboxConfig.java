package spring.sis1.enrollment.infra.outbox;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Switches on @Scheduled (used by OutboxRelay). One scheduler thread is enough: the relay must not run twice at once. */
@Configuration
@EnableScheduling
public class OutboxConfig {
}
