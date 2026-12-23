package by.ipprpo.library.reliability;

import by.ipprpo.library.config.TestConfigs;
import by.ipprpo.library.metrics.LibraryMetrics;
import by.ipprpo.library.model.Book;
import by.ipprpo.library.notification.NotificationService;
import by.ipprpo.library.repository.FaultInjectingBookRepository;
import by.ipprpo.library.repository.InMemoryBookRepository;
import by.ipprpo.library.service.LibraryService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/** Общая подготовка: библиотека, хранилище с имитацией отказа и счётчики. */
final class LibraryFixture {
    static final String KEY = "unit-test-key";
    static final int DAYS = 14;

    final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    final LibraryMetrics metrics = new LibraryMetrics(registry);
    final FaultInjectingBookRepository repository =
            new FaultInjectingBookRepository(new InMemoryBookRepository());
    final LibraryService library;

    LibraryFixture(int maxBooks, int days, int books, NotificationService notifications) {
        library = new LibraryService(repository, TestConfigs.create(maxBooks, days), metrics, KEY, notifications);
        for (int i = 1; i <= books; i++) {
            library.addBook(new Book(title(i), "автор"));
        }
    }

    static String title(int number) {
        return "Книга " + number;
    }

    double operations(String result) {
        return registry.get("application.operations").tag("result", result).counter().count();
    }

    double errors(String type) {
        return registry.get("application.errors").tag("type", type).counter().count();
    }
}
