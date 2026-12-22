package by.ipprpo.library;

import by.ipprpo.library.config.ApplicationConfig;
import by.ipprpo.library.model.Book;
import by.ipprpo.library.model.Reader;
import by.ipprpo.library.service.LibraryService;

/** Неинтерактивная демонстрация: лимит книг, срок выдачи и продление по ключу. */
final class DemoScenario {
    private final LibraryService library;
    private final ApplicationConfig config;

    DemoScenario(LibraryService library, ApplicationConfig config) {
        this.library = library;
        this.config = config;
    }

    void run(String extendKey) {
        Reader reader = new Reader("Демо-читатель");
        int limit = config.getMaxBooksPerReader();
        int period = config.getLoanPeriodDays();

        for (int i = 1; i <= limit + 1; i++) {
            library.addBook(new Book("Демо-книга " + i, "Автор"));
        }

        System.out.println("--- Недопустимый срок выдачи ---");
        expectRejection(() -> library.issueBook("Демо-книга 1", reader, period + 1));

        System.out.println("--- Выдача до лимита: " + limit + " ---");
        for (int i = 1; i <= limit; i++) {
            library.issueBook("Демо-книга " + i, reader);
        }
        System.out.println("Выдано книг: " + limit + ", срок до " + library.getDueDate("Демо-книга 1"));

        System.out.println("--- Превышение лимита ---");
        expectRejection(() -> library.issueBook("Демо-книга " + (limit + 1), reader));

        System.out.println("--- Продление с неверным ключом ---");
        expectRejection(() -> library.extendLoan("Демо-книга 1", 1, extendKey + "-wrong"));

        System.out.println("--- Продление с ключом из окружения ---");
        library.extendLoan("Демо-книга 1", 1, extendKey);
        System.out.println("Новый срок: " + library.getDueDate("Демо-книга 1"));
    }

    private static void expectRejection(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            System.out.println("Отклонено, как и ожидалось: " + e.getMessage());
            return;
        }
        throw new AssertionError("Операция должна была быть отклонена");
    }
}
