package spring.sis3.security.config;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import java.io.IOException;
import java.io.InputStream;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

    private static final Logger log = LoggerFactory.getLogger(JwtConfig.class);

    static final String KEY_ID = "course-enrollment-1";

    @Bean
    public JwtKeys jwtKeys(JwtProperties props) throws IOException {
        boolean hasPrivate = props.privateKey() != null;
        boolean hasPublic = props.publicKey() != null;
        if (hasPrivate && hasPublic) {
            try (InputStream privateIn = props.privateKey().getInputStream();
                 InputStream publicIn = props.publicKey().getInputStream()) {
                RSAPrivateKey privateKey = RsaKeyConverters.pkcs8().convert(privateIn);
                RSAPublicKey publicKey = RsaKeyConverters.x509().convert(publicIn);
                return new JwtKeys(publicKey, privateKey);
            }
        }
        if (hasPrivate || hasPublic) {
            throw new IllegalStateException("Set BOTH jwt.private-key and jwt.public-key, or neither");
        }
        if (!props.allowEphemeralKey()) {

            throw new IllegalStateException("jwt.private-key and jwt.public-key are required "
                    + "(or set jwt.allow-ephemeral-key=true for development)");
        }
        log.warn("No JWT keys configured: generated a throw-away RSA key pair. Tokens stop working when the "
                + "application restarts. Development only.");
        return generateKeys();
    }

    @Bean
    public JwtEncoder jwtEncoder(JwtKeys keys) {
        RSAKey jwk = new RSAKey.Builder(keys.publicKey()).privateKey(keys.privateKey()).keyID(KEY_ID).build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
    }

    @Bean
    public JwtDecoder jwtDecoder(JwtKeys keys, JwtProperties props) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(keys.publicKey()).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(props.issuer()));
        return decoder;
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return converter;
    }

    private static JwtKeys generateKeys() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair pair = generator.generateKeyPair();
            return new JwtKeys((RSAPublicKey) pair.getPublic(), (RSAPrivateKey) pair.getPrivate());
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("RSA is not available in this JVM", ex);
        }
    }
}
