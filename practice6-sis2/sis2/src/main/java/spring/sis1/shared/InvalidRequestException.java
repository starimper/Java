package spring.sis1.shared;

/**
 * A value breaks a domain rule (for example credits = 9) or an unsupported sort property was
 * asked for. Plain Java, no Spring: the web layer maps it to 400.
 */
public class InvalidRequestException extends RuntimeException {
    public InvalidRequestException(String message) {
        super(message);
    }
}
