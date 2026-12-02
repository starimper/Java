package spring.sis3.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import spring.sis3.security.app.AuthService;
import spring.sis3.security.app.IssuedToken;
import spring.sis3.security.app.TokenService;
import spring.sis3.security.config.JwtConfig;
import spring.sis3.security.config.JwtKeys;
import spring.sis3.security.config.JwtProperties;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthServiceTest {

    private final JwtConfig config = new JwtConfig();
    private final JwtProperties props = new JwtProperties(null, null, "course-enrollment", Duration.ofMinutes(15), true);
    private final PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    private AuthService auth;
    private JwtKeys keys;

    @BeforeEach
    void setUp() throws Exception {
        keys = config.jwtKeys(props);
        UserDetails student = User.withUsername("student").password(encoder.encode("student123")).roles("STUDENT").build();
        UserDetails admin = User.withUsername("admin").password(encoder.encode("admin123")).roles("ADMIN").build();
        UserDetails frozen = User.withUsername("frozen").password(encoder.encode("student123")).roles("STUDENT")
                .disabled(true).build();
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(new InMemoryUserDetailsManager(student, admin, frozen));
        provider.setPasswordEncoder(encoder);
        AuthenticationManager manager = new ProviderManager(provider);
        auth = new AuthService(manager, new TokenService(config.jwtEncoder(keys), props, Clock.systemUTC()));
    }

    private Jwt decode(IssuedToken token) {
        return config.jwtDecoder(keys, props).decode(token.value());
    }

    @Test
    void correctCredentialsGiveATokenWithTheUserAndTheRoles() {
        Jwt jwt = decode(auth.login("admin", "admin123"));

        assertEquals("admin", jwt.getSubject());
        assertEquals(List.of("ROLE_ADMIN"), jwt.getClaimAsStringList("roles"));
    }

    @Test
    void aWrongPasswordIsBadCredentials() {
        assertThrows(BadCredentialsException.class, () -> auth.login("student", "wrong"));
    }

    @Test
    void anUnknownUserIsTheSameBadCredentialsAsAWrongPassword() {
        assertThrows(BadCredentialsException.class, () -> auth.login("ghost", "student123"));
    }

    @Test
    void aDisabledAccountCannotLogInEvenWithTheRightPassword() {
        assertThrows(DisabledException.class, () -> auth.login("frozen", "student123"));
    }
}
