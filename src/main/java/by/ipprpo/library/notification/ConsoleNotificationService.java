package by.ipprpo.library.notification;

/** Учебная реализация: уведомление выводится в консоль. */
public class ConsoleNotificationService implements NotificationService {
    @Override
    public void sendNotification(String message) {
        System.out.println("Уведомление: " + message);
    }
}
