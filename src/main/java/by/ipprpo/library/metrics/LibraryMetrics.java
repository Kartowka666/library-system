package by.ipprpo.library.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Все метрики библиотеки в одном месте.
 * Имена с точками Prometheus Registry превращает в имена с подчёркиваниями:
 * application.operations -> application_operations_total.
 */
public class LibraryMetrics {
    private final Counter operations;
    private final Counter success;
    private final Counter errors;
    private final Counter issued;
    private final Counter returned;
    private final Counter unavailable;
    private final AtomicInteger onLoan = new AtomicInteger();
    private final Timer duration;

    public LibraryMetrics(MeterRegistry registry) {
        operations = Counter.builder("application.operations")
                .description("Все попытки выдачи и возврата")
                .register(registry);
        success = Counter.builder("application.operations.success")
                .description("Успешные операции")
                .register(registry);
        errors = Counter.builder("application.operations.error")
                .description("Операции, завершившиеся ошибкой или отказом")
                .register(registry);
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

    /** Выполняет операцию и учитывает общий счётчик, результат и длительность. */
    public void recordOperation(Runnable operation) {
        operations.increment();
        Timer.Sample sample = Timer.start();
        try {
            operation.run();
            success.increment();
        } catch (RuntimeException e) {
            errors.increment();
            throw e;
        } finally {
            sample.stop(duration);
        }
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
