package spring.sis3.shared;

/** A resource that was asked for by id does not exist. Mapped to 404. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
