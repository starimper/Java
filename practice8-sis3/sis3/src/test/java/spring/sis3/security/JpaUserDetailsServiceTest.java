package spring.sis3.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import spring.sis3.security.infra.AppUserEntity;
import spring.sis3.security.infra.AppUserRepository;
import spring.sis3.security.infra.JpaUserDetailsService;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JpaUserDetailsServiceTest {

    private final AppUserRepository users = mock(AppUserRepository.class);
    private final JpaUserDetailsService service = new JpaUserDetailsService(users);

    @Test
    void aStoredUserBecomesUserDetailsWithRolePrefixedAuthoritiesAndTheStoredHash() {
        when(users.findByUsername("student")).thenReturn(Optional.of(
                new AppUserEntity("student", "{bcrypt}$2a$10$hash", true, Set.of("STUDENT"))));

        UserDetails details = service.loadUserByUsername("student");

        assertEquals("student", details.getUsername());
        assertEquals("{bcrypt}$2a$10$hash", details.getPassword());
        assertEquals(Set.of("ROLE_STUDENT"),
                Set.copyOf(details.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList()));
        assertTrue(details.isEnabled());
    }

    @Test
    void aDisabledUserIsMarkedDisabled() {
        when(users.findByUsername("frozen")).thenReturn(Optional.of(
                new AppUserEntity("frozen", "{bcrypt}$2a$10$hash", false, Set.of("STUDENT"))));

        assertFalse(service.loadUserByUsername("frozen").isEnabled());
    }

    @Test
    void anUnknownUserIsUsernameNotFoundAndTheMessageDoesNotEchoTheName() {
        when(users.findByUsername("ghost")).thenReturn(Optional.empty());

        UsernameNotFoundException ex = assertThrows(UsernameNotFoundException.class,
                () -> service.loadUserByUsername("ghost"));

        assertFalse(ex.getMessage().contains("ghost"));
    }
}
