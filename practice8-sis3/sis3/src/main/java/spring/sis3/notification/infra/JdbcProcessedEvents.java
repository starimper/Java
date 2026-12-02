package spring.sis3.notification.infra;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import spring.sis3.notification.domain.ProcessedEvents;

import java.util.UUID;

@Repository
public class JdbcProcessedEvents implements ProcessedEvents {

    private final JdbcTemplate jdbc;

    public JdbcProcessedEvents(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean markIfNew(UUID eventId) {

        return jdbc.update("INSERT INTO processed_event (event_id) VALUES (?) ON CONFLICT DO NOTHING", eventId) == 1;
    }
}
