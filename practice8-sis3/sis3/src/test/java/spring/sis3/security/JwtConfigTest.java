package spring.sis3.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.FileSystemResource;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import spring.sis3.security.app.TokenService;
import spring.sis3.security.app.IssuedToken;
import spring.sis3.security.config.JwtConfig;
import spring.sis3.security.config.JwtKeys;
import spring.sis3.security.config.JwtProperties;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtConfigTest {

    private final JwtConfig config = new JwtConfig();

    private JwtProperties ephemeral() {
        return new JwtProperties(null, null, "course-enrollment", Duration.ofMinutes(15), true);
    }

    @Test
    void aSignedTokenIsVerifiedAndItsClaimsComeBack() throws Exception {
        JwtProperties props = ephemeral();
        JwtKeys keys = config.jwtKeys(props);
        JwtEncoder encoder = config.jwtEncoder(keys);
        JwtDecoder decoder = config.jwtDecoder(keys, props);

        IssuedToken token = new TokenService(encoder, props, Clock.systemUTC())
                .issue("student", List.of("ROLE_STUDENT"));
        Jwt jwt = decoder.decode(token.value());

        assertEquals("student", jwt.getSubject());
        assertEquals("course-enrollment", jwt.getClaimAsString("iss"));
        assertEquals(List.of("ROLE_STUDENT"), jwt.getClaimAsStringList("roles"));
        assertEquals(900, Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()).toSeconds());
        assertEquals(900, token.expiresInSeconds());
    }

    @Test
    void theRolesClaimBecomesAuthoritiesWithoutAnyPrefixAdded() throws Exception {
        JwtProperties props = ephemeral();
        JwtKeys keys = config.jwtKeys(props);
        IssuedToken token = new TokenService(config.jwtEncoder(keys), props, Clock.systemUTC())
                .issue("admin", List.of("ROLE_ADMIN"));
        Jwt jwt = config.jwtDecoder(keys, props).decode(token.value());

        AbstractAuthenticationToken authentication = config.jwtAuthenticationConverter().convert(jwt);

        List<String> authorities = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        assertEquals(List.of("ROLE_ADMIN"), authorities);
    }

    @Test
    void withoutKeysAndWithoutPermissionToGenerateOneStartupFails() {
        JwtProperties strict = new JwtProperties(null, null, "course-enrollment", Duration.ofMinutes(15), false);

        assertThrows(IllegalStateException.class, () -> config.jwtKeys(strict));
    }

    @Test
    void onlyOneOfTheTwoKeysIsAConfigurationError(@TempDir Path dir) throws Exception {
        Path privateKey = dir.resolve("private.pem");
        Files.writeString(privateKey, "irrelevant");
        JwtProperties half = new JwtProperties(new FileSystemResource(privateKey), null, "course-enrollment",
                Duration.ofMinutes(15), true);

        assertThrows(IllegalStateException.class, () -> config.jwtKeys(half));
    }

    @Test
    void keysAreLoadedFromPemFiles(@TempDir Path dir) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        Path privateFile = dir.resolve("private.pem");
        Path publicFile = dir.resolve("public.pem");
        Files.writeString(privateFile, pem("PRIVATE KEY", pair.getPrivate().getEncoded()), StandardCharsets.US_ASCII);
        Files.writeString(publicFile, pem("PUBLIC KEY", pair.getPublic().getEncoded()), StandardCharsets.US_ASCII);
        JwtProperties props = new JwtProperties(new FileSystemResource(privateFile), new FileSystemResource(publicFile),
                "course-enrollment", Duration.ofMinutes(15), false);

        JwtKeys keys = config.jwtKeys(props);

        assertArrayEquals(pair.getPrivate().getEncoded(), keys.privateKey().getEncoded());
        assertArrayEquals(pair.getPublic().getEncoded(), keys.publicKey().getEncoded());

        IssuedToken token = new TokenService(config.jwtEncoder(keys), props, Clock.systemUTC())
                .issue("admin", List.of("ROLE_ADMIN"));
        assertEquals("admin", config.jwtDecoder(keys, props).decode(token.value()).getSubject());
    }

    private static String pem(String type, byte[] der) {
        String body = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII)).encodeToString(der);
        return "-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n";
    }
}
