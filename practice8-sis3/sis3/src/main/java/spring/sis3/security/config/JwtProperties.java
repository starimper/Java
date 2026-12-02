package spring.sis3.security.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.core.io.Resource;

import java.time.Duration;

@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        Resource privateKey,
        Resource publicKey,
        @DefaultValue("course-enrollment") String issuer,
        @DefaultValue("15m") Duration accessTokenTtl,
        @DefaultValue("false") boolean allowEphemeralKey) {
}
