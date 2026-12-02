package spring.sis3.notification.domain;

import java.util.UUID;

public interface ProcessedEvents {

    boolean markIfNew(UUID eventId);
}
