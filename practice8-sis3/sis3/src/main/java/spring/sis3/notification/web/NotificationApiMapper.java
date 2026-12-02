package spring.sis3.notification.web;

import org.springframework.stereotype.Component;
import spring.sis3.notification.domain.Notification;
import spring.sis3.notification.web.dto.NotificationResponse;

@Component
public class NotificationApiMapper {

    public NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(n.id(), n.studentId(), n.courseId(), n.message(), n.createdAt());
    }
}
