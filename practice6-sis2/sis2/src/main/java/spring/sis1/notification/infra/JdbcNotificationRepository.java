package spring.sis1.notification.infra;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import spring.sis1.notification.domain.Notification;
import spring.sis1.notification.domain.NotificationRepository;

import java.sql.PreparedStatement;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

/** JDBC adapter for the notification table (two tiny tables do not need JPA entities and mappers). */
@Repository
public class JdbcNotificationRepository implements NotificationRepository {

    private static final RowMapper<Notification> MAPPER = (rs, rowNum) -> new Notification(
            rs.getLong("id"),
            rs.getLong("student_id"),
            rs.getLong("course_id"),
            rs.getString("message"),
            rs.getObject("created_at", OffsetDateTime.class).toInstant());

    private final JdbcTemplate jdbc;

    public JdbcNotificationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Notification save(Notification n) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO notification (student_id, course_id, message, created_at) VALUES (?, ?, ?, ?)",
                    new String[] {"id"});
            ps.setLong(1, n.studentId());
            ps.setLong(2, n.courseId());
            ps.setString(3, n.message());
            ps.setObject(4, OffsetDateTime.ofInstant(n.createdAt(), ZoneOffset.UTC));
            return ps;
        }, keys);
        long id = keys.getKey().longValue();
        return new Notification(id, n.studentId(), n.courseId(), n.message(), n.createdAt());
    }

    @Override
    public List<Notification> findByStudent(long studentId) {
        return jdbc.query("SELECT id, student_id, course_id, message, created_at FROM notification "
                + "WHERE student_id = ? ORDER BY id DESC", MAPPER, studentId);
    }
}
