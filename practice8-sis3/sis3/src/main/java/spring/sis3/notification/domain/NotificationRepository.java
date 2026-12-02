package spring.sis3.notification.domain;

import java.util.List;

public interface NotificationRepository {

    Notification save(Notification notification);

    List<Notification> findByStudent(long studentId);
}
