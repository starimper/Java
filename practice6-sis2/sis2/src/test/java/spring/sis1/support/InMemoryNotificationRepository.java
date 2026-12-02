package spring.sis1.support;

import spring.sis1.notification.domain.Notification;
import spring.sis1.notification.domain.NotificationRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Second adapter for the NotificationRepository port. */
public class InMemoryNotificationRepository implements NotificationRepository {

    private final List<Notification> store = new ArrayList<>();
    private long nextId = 1;

    @Override
    public synchronized Notification save(Notification n) {
        Notification saved = new Notification(nextId++, n.studentId(), n.courseId(), n.message(), n.createdAt());
        store.add(saved);
        return saved;
    }

    @Override
    public synchronized List<Notification> findByStudent(long studentId) {
        return store.stream()
                .filter(n -> n.studentId() == studentId)
                .sorted(Comparator.comparing(Notification::id).reversed())
                .toList();
    }

    public synchronized int count() {
        return store.size();
    }
}
