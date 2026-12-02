package spring.sis3.security.app;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthenticationManager authentication;
    private final TokenService tokens;

    public AuthService(AuthenticationManager authentication, TokenService tokens) {
        this.authentication = authentication;
        this.tokens = tokens;
    }

    public IssuedToken login(String username, String password) {
        Authentication result = authentication.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(username, password));
        return tokens.issue(result.getName(),
                result.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
    }
}
