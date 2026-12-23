package by.ipprpo.library.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import by.ipprpo.library.repository.StorageUnavailableException;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Все метрики библиотеки в одном месте.
 * Имена с точками Prometheus Registry превращает в имена с подчёркиваниями:
 * application.operations -> application_operations_total{result="success|error"},
 * application.errors -> application_errors_total{type="..."}.
 */
public class LibraryMetrics {
    private final Counter success;
    private final Counter failed;
    private final Map<ErrorType, Counter> errors = new EnumMap<>(ErrorType.class);
    private final Counter issued;
    private final Counter returned;
    private final Counter unavailable;
    private final AtomicInteger onLoan = new AtomicInteger();
    private final Timer duration;

    public LibraryMetrics(MeterRegistry registry) {
        success = operationCounter(registry, "success");
        failed = operationCounter(registry, "error");
        // Все причины регистрируются сразу, чтобы в Prometheus были нули, а не пустота
        for (ErrorType type : ErrorType.values()) {
            errors.put(type, Counter.builder("application.errors")
                    .description("Обнаруженные ошибки по причинам")
                    .tag("type", type.label())
                    .register(registry));
        }
        issued = Counter.builder("library.books.issued")
                .description("Выданные книги")
                .register(registry);
        returned = Counter.builder("library.books.returned")
                .description("Возвращённые книги")
                .register(registry);
        unavailable = Counter.builder("library.books.unavailable.attempts")
                .description("Попытки работы с недоступной книгой")
                .register(registry);
        Gauge.builder("library.books.on.loan", onLoan, AtomicInteger::get)
                .description("Книг на руках сейчас")
                .register(registry);
        duration = Timer.builder("application.operation.duration")
                .description("Длительность операций выдачи и возврата")
                .register(registry);
    }

    private static Counter operationCounter(MeterRegistry registry, String result) {
        return Counter.builder("application.operations")
                .description("Операции выдачи, возврата и продления по результату")
                .tag("result", result)
                .register(registry);
    }

    /** Выполняет операцию и учитывает результат, причину ошибки и длительность. */
    public void recordOperation(Runnable operation) {
        Timer.Sample sample = Timer.start();
        try {
            operation.run();
            success.increment();
        } catch (RuntimeException e) {
            failed.increment();
            recordError(classify(e));
            throw e;
        } finally {
            sample.stop(duration);
        }
    }

    /** Учитывает ошибку, не связанную с результатом операции (конфигурация, уведомления). */
    public void recordError(ErrorType type) {
        errors.get(type).increment();
    }

    private static ErrorType classify(RuntimeException error) {
        if (error instanceof IllegalArgumentException) {
            return ErrorType.VALIDATION;
        }
        if (error instanceof IllegalStateException) {
            return ErrorType.BUSINESS;
        }
        if (error instanceof SecurityException) {
            return ErrorType.SECURITY;
        }
        if (error instanceof StorageUnavailableException) {
            return ErrorType.DEPENDENCY;
        }
        return ErrorType.TECHNICAL;
    }

    public void bookIssued() {
        issued.increment();
        onLoan.incrementAndGet();
    }

    public void bookReturned() {
        returned.increment();
        onLoan.decrementAndGet();
    }

    public void bookUnavailable() {
        unavailable.increment();
    }
}
