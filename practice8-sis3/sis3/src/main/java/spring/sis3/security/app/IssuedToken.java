package spring.sis3.security.app;

public record IssuedToken(String value, long expiresInSeconds) {
}
