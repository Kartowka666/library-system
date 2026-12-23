package by.ipprpo.library.metrics;

import java.util.Locale;

/** Причина ошибки: значение метки type у метрики application_errors_total. */
public enum ErrorType {
    /** Конфигурация отсутствует или недопустима. */
    CONFIGURATION,
    /** Некорректные входные данные. */
    VALIDATION,
    /** Нарушено бизнес-правило: лимит, книга занята. */
    BUSINESS,
    /** Неверный или не настроенный ключ доступа. */
    SECURITY,
    /** Отказ внешней зависимости: хранилище, уведомления. */
    DEPENDENCY,
    /** Непредвиденная техническая ошибка. */
    TECHNICAL;

    public String label() {
        return name().toLowerCase(Locale.ROOT);
    }
}
