package by.ipprpo.library.notification;

/** Переключает обычную и отказавшую службу во время работы меню. */
public class SwitchableNotificationService implements NotificationService {
    private final NotificationService working = new ConsoleNotificationService();
    private final NotificationService broken = new FailingNotificationService();
    private boolean failing;

    public void setFailing(boolean failing) {
        this.failing = failing;
    }

    public boolean isFailing() {
        return failing;
    }

    @Override
    public void sendNotification(String message) {
        (failing ? broken : working).sendNotification(message);
    }
}
