package spring.sis3.notification.domain;

import java.util.UUID;

/** Port: the memory of a consumer. It is what makes a consumer idempotent. */
public interface ProcessedEvents {

    /**
     * Remembers the event id.
     *
     * @return true if the id was new, false if this event was handled before (a duplicate)
     */
    boolean markIfNew(UUID eventId);
}
