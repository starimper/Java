package spring.sis3.support;

import spring.sis3.notification.domain.ProcessedEvents;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Second adapter for the ProcessedEvents port: a set instead of the processed_event table. */
public class InMemoryProcessedEvents implements ProcessedEvents {

    private final Set<UUID> seen = new HashSet<>();

    @Override
    public boolean markIfNew(UUID eventId) {
        return seen.add(eventId);
    }

    public int size() {
        return seen.size();
    }
}
