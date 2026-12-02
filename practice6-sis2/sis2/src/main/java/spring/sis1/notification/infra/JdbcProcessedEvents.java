package spring.sis1.notification.infra;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import spring.sis1.notification.domain.ProcessedEvents;

import java.util.UUID;

/** Plain SQL: the primary key makes "insert if new" atomic, even with several consumers racing. */
@Repository
public class JdbcProcessedEvents implements ProcessedEvents {

    private final JdbcTemplate jdbc;

    public JdbcProcessedEvents(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean markIfNew(UUID eventId) {
        // 1 row inserted = first time; 0 rows = the id was already there = duplicate
        return jdbc.update("INSERT INTO processed_event (event_id) VALUES (?) ON CONFLICT DO NOTHING", eventId) == 1;
    }
}
