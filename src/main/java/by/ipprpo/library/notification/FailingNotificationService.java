package by.ipprpo.library.notification;

/** Имитация недоступной службы уведомлений. */
public class FailingNotificationService implements NotificationService {
    @Override
    public void sendNotification(String message) {
        throw new IllegalStateException("Служба уведомлений недоступна");
    }
}
