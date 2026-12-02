package spring.sis1.notification.domain;

import java.util.List;

/** Port: where notifications are stored. Implemented in infra with JDBC. */
public interface NotificationRepository {

    Notification save(Notification notification);

    /** Newest first. */
    List<Notification> findByStudent(long studentId);
}
